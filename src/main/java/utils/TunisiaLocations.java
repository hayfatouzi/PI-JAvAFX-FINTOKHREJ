package utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gouvernorats + délégations ("régions" dans l'UI).
 *
 * IMPORTANT (problème): si l'app n'a pas Internet (ou Overpass est bloqué),
 * la liste des gouvernorats tombe sur un fallback, mais les régions restent vides.
 *
 * Fix: on charge un dataset OFFLINE (resource: /data/tn_locations.json) et on l'utilise
 * en priorité. Overpass reste en "bonus" si l'accès réseau fonctionne.
 */
public class TunisiaLocations {

    // --- OFFLINE DATA (works without internet) ---
    private static final String OFFLINE_RESOURCE = "/data/tn_locations.json";
    private static volatile Map<String, List<String>> offlineGovToRegions = null; // normalized gov -> regions
    private static volatile List<String> offlineGovernorates = null;

    // --- ONLINE (Overpass) ---
    private static final String OVERPASS_URL = "https://overpass-api.de/api/interpreter";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private static volatile Map<String, Long> governorateToRelId = null; // name -> relation id
    private static final Map<String, List<String>> regionsCache = new ConcurrentHashMap<>();

    private static final Path CACHE_DIR = Path.of(System.getProperty("user.home"), ".fin-tokhroj");
    private static final Path CACHE_FILE = CACHE_DIR.resolve("locations_cache.json");

    // ---------- PUBLIC ----------
    public static CompletableFuture<List<String>> governoratesAsync() {
        // 1) OFFLINE first
        loadOfflineDataIfPresent();
        if (offlineGovernorates != null && !offlineGovernorates.isEmpty()) {
            return CompletableFuture.completedFuture(new ArrayList<>(offlineGovernorates));
        }

        // 2) ONLINE cache
        if (governorateToRelId != null && !governorateToRelId.isEmpty()) {
            return CompletableFuture.completedFuture(sortedKeys(governorateToRelId));
        }

        // 3) Disk cache
        loadDiskCacheIfExists();
        if (governorateToRelId != null && !governorateToRelId.isEmpty()) {
            return CompletableFuture.completedFuture(sortedKeys(governorateToRelId));
        }

        // 4) Overpass
        return fetchGovernoratesFromApi()
                .handle((list, ex) -> {
                    if (ex == null && list != null && !list.isEmpty()) return list;

                    // fallback minimal gouvernorats (au moins la liste marche)
                    List<String> fallback = List.of(
                            "Tunis","Ariana","Ben Arous","Manouba","Nabeul","Zaghouan","Bizerte","Béja",
                            "Jendouba","Le Kef","Siliana","Sousse","Monastir","Mahdia","Sfax","Kairouan",
                            "Kasserine","Sidi Bouzid","Gabès","Médenine","Tataouine","Gafsa","Tozeur","Kébili"
                    );
                    Map<String, Long> tmp = new LinkedHashMap<>();
                    for (String g : fallback) tmp.put(g, -1L);
                    governorateToRelId = tmp;
                    persistDiskCacheSafe();
                    return new ArrayList<>(fallback);
                });
    }

    public static CompletableFuture<List<String>> regionsAsync(String governorateName) {
        if (governorateName == null || governorateName.isBlank()) {
            return CompletableFuture.completedFuture(List.of());
        }

        // 1) OFFLINE first
        loadOfflineDataIfPresent();
        if (offlineGovToRegions != null && !offlineGovToRegions.isEmpty()) {
            List<String> offline = offlineGovToRegions.get(normKey(governorateName));
            if (offline != null && !offline.isEmpty()) {
                return CompletableFuture.completedFuture(new ArrayList<>(offline));
            }
        }

        // 2) In-memory cache (from previous online calls / disk cache)
        List<String> cached = regionsCache.get(governorateName);
        if (cached != null && !cached.isEmpty()) {
            return CompletableFuture.completedFuture(new ArrayList<>(cached));
        }

        // 3) Disk cache
        loadDiskCacheIfExists();
        cached = regionsCache.get(governorateName);
        if (cached != null && !cached.isEmpty()) {
            return CompletableFuture.completedFuture(new ArrayList<>(cached));
        }

        // 4) Overpass (needs OSM relation id)
        return governoratesAsync().thenCompose(govs -> {
            Long relId = (governorateToRelId == null) ? null : governorateToRelId.get(governorateName);

            // si on n'a pas l'id OSM, on ne peut pas requêter proprement
            if (relId == null || relId <= 0) {
                return CompletableFuture.completedFuture(List.of());
            }

            return fetchRegionsFromApi(relId)
                    .handle((list, ex) -> {
                        if (ex == null && list != null && !list.isEmpty()) {
                            regionsCache.put(governorateName, list);
                            persistDiskCacheSafe();
                            return new ArrayList<>(list);
                        }
                        return List.of();
                    });
        });
    }

    // ---------- OFFLINE LOADER ----------
    private static void loadOfflineDataIfPresent() {
        if (offlineGovToRegions != null && offlineGovernorates != null) return;

        Map<String, List<String>> map = new LinkedHashMap<>();
        List<String> govs = new ArrayList<>();

        try (InputStream in = TunisiaLocations.class.getResourceAsStream(OFFLINE_RESOURCE)) {
            if (in == null) {
                offlineGovToRegions = Map.of();
                offlineGovernorates = List.of();
                return;
            }

            Map<String, Object> root = MAPPER.readValue(in, new TypeReference<>() {});
            Object dataObj = root.get("data");
            if (!(dataObj instanceof List<?> list)) {
                offlineGovToRegions = Map.of();
                offlineGovernorates = List.of();
                return;
            }

            for (Object item : list) {
                if (!(item instanceof Map<?, ?> m)) continue;

                String gov = asString(m.get("gouvernorat"));
                if (gov.isBlank()) continue;

                List<String> regions = new ArrayList<>();
                Object regObj = m.get("regions");
                if (regObj instanceof List<?> regs) {
                    for (Object r : regs) {
                        String rr = asString(r);
                        if (!rr.isBlank()) regions.add(rr);
                    }
                }

                // sort regions for better UX
                regions.sort(String.CASE_INSENSITIVE_ORDER);

                govs.add(gov);
                map.put(normKey(gov), regions);
            }

            // sort governorates for better UX
            govs.sort(String.CASE_INSENSITIVE_ORDER);

            offlineGovToRegions = map;
            offlineGovernorates = govs;

        } catch (Exception e) {
            // keep app running even if resource is corrupted
            offlineGovToRegions = Map.of();
            offlineGovernorates = List.of();
        }
    }

    private static String normKey(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.isEmpty()) return "";

        // remove accents
        t = Normalizer.normalize(t, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");

        // keep letters/digits, normalize separators
        t = t.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", " ")
                .trim();

        return t;
    }

    // ---------- OVERPASS ----------
    private static CompletableFuture<List<String>> fetchGovernoratesFromApi() {
        String query = """
                [out:json][timeout:25];
                area["ISO3166-1"="TN"][admin_level=2]->.tn;
                (
                  relation["boundary"="administrative"]["admin_level"="4"](area.tn);
                );
                out tags;
                """;

        return postOverpass(query).thenApply(json -> {
            Map<String, Object> root = readJson(json);
            List<Map<String, Object>> elements =
                    (List<Map<String, Object>>) root.getOrDefault("elements", List.of());

            Map<String, Long> map = new LinkedHashMap<>();
            for (Map<String, Object> el : elements) {
                Object idObj = el.get("id");
                Map<String, Object> tags = (Map<String, Object>) el.getOrDefault("tags", Map.of());
                if (idObj == null || tags == null) continue;

                long relId = ((Number) idObj).longValue();

                String nameFr = asString(tags.get("name:fr"));
                String nameEn = asString(tags.get("name:en"));
                String name = asString(tags.get("name"));

                String picked = firstNonBlank(nameFr, nameEn, name);
                if (picked.isBlank()) continue;

                map.putIfAbsent(picked, relId);
            }

            governorateToRelId = map;
            persistDiskCacheSafe();

            return sortedKeys(map);
        });
    }

    private static CompletableFuture<List<String>> fetchRegionsFromApi(long governorateRelId) {
        String query = """
                [out:json][timeout:25];
                rel(%d)->.g;
                map_to_area.g->.ga;
                (
                  relation["boundary"="administrative"]["admin_level"~"6|7|8"](area.ga);
                  way["boundary"="administrative"]["admin_level"~"6|7|8"](area.ga);
                );
                out tags;
                """.formatted(governorateRelId);

        return postOverpass(query).thenApply(json -> {
            Map<String, Object> root = readJson(json);
            List<Map<String, Object>> elements =
                    (List<Map<String, Object>>) root.getOrDefault("elements", List.of());

            Set<String> names = new LinkedHashSet<>();
            for (Map<String, Object> el : elements) {
                Map<String, Object> tags = (Map<String, Object>) el.getOrDefault("tags", Map.of());
                if (tags == null) continue;

                String nameFr = asString(tags.get("name:fr"));
                String nameEn = asString(tags.get("name:en"));
                String name = asString(tags.get("name"));

                String picked = firstNonBlank(nameFr, nameEn, name);
                if (!picked.isBlank()) names.add(picked);
            }

            List<String> list = new ArrayList<>(names);
            list.sort(String.CASE_INSENSITIVE_ORDER);
            return list;
        });
    }

    private static CompletableFuture<String> postOverpass(String query) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(OVERPASS_URL))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("User-Agent", "FinTokhroj-JavaFX/1.0")
                .POST(HttpRequest.BodyPublishers.ofString("data=" + urlEncode(query)))
                .build();

        return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(resp -> {
                    if (resp.statusCode() != 200) {
                        throw new RuntimeException("Overpass HTTP " + resp.statusCode());
                    }
                    return resp.body();
                });
    }

    private static String urlEncode(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    // ---------- DISK CACHE ----------
    private static void loadDiskCacheIfExists() {
        try {
            if (!Files.exists(CACHE_FILE)) return;

            Map<String, Object> root = MAPPER.readValue(Files.readString(CACHE_FILE), new TypeReference<>() {});
            Object govObj = root.get("governorates");
            Object regObj = root.get("regions");

            if (govObj instanceof Map<?, ?> govMap) {
                Map<String, Long> tmp = new LinkedHashMap<>();
                for (var e : govMap.entrySet()) {
                    tmp.put(String.valueOf(e.getKey()), ((Number) e.getValue()).longValue());
                }
                if (!tmp.isEmpty()) governorateToRelId = tmp;
            }

            if (regObj instanceof Map<?, ?> regMap) {
                for (var e : regMap.entrySet()) {
                    String gov = String.valueOf(e.getKey());
                    List<String> list = new ArrayList<>();
                    if (e.getValue() instanceof List<?> l) {
                        for (Object o : l) list.add(String.valueOf(o));
                    }
                    if (!list.isEmpty()) regionsCache.put(gov, list);
                }
            }
        } catch (Exception ignored) {}
    }

    private static void persistDiskCacheSafe() {
        try {
            Files.createDirectories(CACHE_DIR);

            Map<String, Object> root = new LinkedHashMap<>();
            root.put("governorates", governorateToRelId == null ? Map.of() : governorateToRelId);
            root.put("regions", regionsCache);

            String json = MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root);
            Files.writeString(CACHE_FILE, json, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }

    // ---------- JSON HELPERS ----------
    private static Map<String, Object> readJson(String json) {
        try {
            return MAPPER.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new RuntimeException("JSON parse error", e);
        }
    }

    private static String asString(Object o) {
        return (o == null) ? "" : String.valueOf(o).trim();
    }

    private static String firstNonBlank(String... xs) {
        for (String x : xs) if (x != null && !x.trim().isEmpty()) return x.trim();
        return "";
    }

    private static List<String> sortedKeys(Map<String, Long> map) {
        List<String> list = new ArrayList<>(map.keySet());
        list.sort(String.CASE_INSENSITIVE_ORDER);
        return list;
    }
}