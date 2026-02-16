package controllers;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Callback;

import models.AnnonceSortie;
import models.StatutAnnonceSortie;
import services.AnnonceSortieService;
import services.ParticipationAnnonceService;
import utils.TunisiaLocations;
import utils.Session;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AnnonceFormController {

    private static final int DEFAULT_USER_ID = 1;

    @FXML private Label lblTitle;

    @FXML private TextField tfTitre;
    @FXML private TextArea taDescription;

    @FXML private ComboBox<String> cbGouvernorat;
    @FXML private ComboBox<String> cbRegion;

    @FXML private TextField tfPointRencontre;
    @FXML private TextField tfType;
    @FXML private DatePicker dpDate;
    @FXML private TextField tfHeure;

    @FXML private Slider slBudget;
    @FXML private TextField tfBudget;

    @FXML private Spinner<Integer> spPlaces;

    @FXML private TextField tfImageUrl;
    @FXML private ChoiceBox<StatutAnnonceSortie> cbStatut;

    @FXML private VBox questionsBox;
    @FXML private Button btnSave;

    // preview
    @FXML private ImageView imgPreview;
    @FXML private Label lblPrevTitle;
    @FXML private Label lblPrevWhere;
    @FXML private Label lblPrevWhen;
    @FXML private Label lblPrevMeta;

    private final AnnonceSortieService service = new AnnonceSortieService();
    private final ParticipationAnnonceService participationService = new ParticipationAnnonceService();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.FRANCE);

    private AnnonceSortie current;
    private boolean syncingBudget = false;
    private boolean internalSettingGov = false;

    // verrouillage
    private boolean lockedByParticipation = false;
    private int confirmedCount = 0;

    @FXML
    public void initialize() {
        cbStatut.getItems().setAll(StatutAnnonceSortie.values());
        cbStatut.setValue(StatutAnnonceSortie.OUVERTE);

        cbGouvernorat.setDisable(true);
        cbRegion.setDisable(true);
        cbGouvernorat.setPromptText("Chargement...");
        cbRegion.setPromptText("Choisir une région...");

        TunisiaLocations.governoratesAsync().thenAccept(list -> Platform.runLater(() -> {
            cbGouvernorat.getItems().setAll(list);
            cbGouvernorat.setDisable(false);
            cbGouvernorat.setPromptText("Choisir un gouvernorat...");
        }));

        cbGouvernorat.setOnAction(e -> {
            if (internalSettingGov) return;

            String gov = cbGouvernorat.getValue();
            cbRegion.getItems().clear();
            cbRegion.setDisable(true);
            cbRegion.setPromptText("Chargement...");

            TunisiaLocations.regionsAsync(gov).thenAccept(regions -> Platform.runLater(() -> {
                cbRegion.getItems().setAll(regions);
                cbRegion.setDisable(false);
                cbRegion.setPromptText("Choisir une région...");
                cbRegion.setValue(null);
                updatePreview();
            }));
        });

        cbRegion.setOnAction(e -> updatePreview());

        LocalDate today = LocalDate.now();
        dpDate.setValue(today);
        dpDate.setDayCellFactory(getNoPastDatesFactory(today));
        dpDate.setOnAction(e -> updatePreview());

        tfHeure.setText("09:00");
        tfHeure.textProperty().addListener((obs, o, n) -> updatePreview());

        spPlaces.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 500, 5));
        spPlaces.valueProperty().addListener((obs, o, n) -> updatePreview());

        slBudget.valueProperty().addListener((obs, o, n) -> {
            if (syncingBudget) return;
            syncingBudget = true;
            tfBudget.setText(String.valueOf(n.intValue()));
            syncingBudget = false;
            updatePreview();
        });

        tfBudget.setText("20");
        tfBudget.textProperty().addListener((obs, o, n) -> {
            if (syncingBudget) return;
            String s = (n == null) ? "" : n.trim().replace(",", ".");
            if (s.isEmpty()) { updatePreview(); return; }
            try {
                double v = Double.parseDouble(s);
                syncingBudget = true;
                slBudget.setValue(Math.max(0, Math.min(500, v)));
                syncingBudget = false;
                updatePreview();
            } catch (Exception ignored) {
                updatePreview();
            }
        });

        tfImageUrl.textProperty().addListener((obs, o, n) -> updatePreviewImage(n));

        questionsBox.getChildren().clear();

        tfTitre.textProperty().addListener((obs, o, n) -> updatePreview());
        tfType.textProperty().addListener((obs, o, n) -> updatePreview());
        tfPointRencontre.textProperty().addListener((obs, o, n) -> updatePreview());
        cbStatut.valueProperty().addListener((obs, o, n) -> updatePreview());

        BooleanBinding invalid = Bindings.createBooleanBinding(
                () -> !isFormValid(),
                tfTitre.textProperty(),
                tfType.textProperty(),
                tfPointRencontre.textProperty(),
                cbGouvernorat.valueProperty(),
                cbRegion.valueProperty(),
                dpDate.valueProperty(),
                tfHeure.textProperty(),
                tfBudget.textProperty(),
                spPlaces.valueProperty()
        );
        btnSave.disableProperty().bind(invalid);

        updatePreview();
    }

    private Callback<DatePicker, DateCell> getNoPastDatesFactory(LocalDate today) {
        return dp -> new DateCell() {
            @Override public void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) return;
                setDisable(item.isBefore(today));
            }
        };
    }

    public void setAnnonce(AnnonceSortie annonce) {
        this.current = annonce;

        if (annonce == null) {
            lblTitle.setText("Ajouter une annonce");
            lockedByParticipation = false;
            confirmedCount = 0;
            updatePreview();
            return;
        }

        lblTitle.setText("Modifier une annonce");

        tfTitre.setText(annonce.getTitre());
        taDescription.setText(annonce.getDescription());

        tfPointRencontre.setText(annonce.getPointRencontre());
        tfType.setText(annonce.getTypeActivite());

        if (annonce.getDateSortie() != null) {
            dpDate.setValue(annonce.getDateSortie().toLocalDate());
            tfHeure.setText(annonce.getDateSortie().toLocalTime().toString().substring(0, 5));
        }

        syncingBudget = true;
        slBudget.setValue(Math.max(0, Math.min(500, annonce.getBudgetMax())));
        tfBudget.setText(String.valueOf(annonce.getBudgetMax()));
        syncingBudget = false;

        spPlaces.getValueFactory().setValue(annonce.getNbPlaces());

        tfImageUrl.setText(annonce.getImageUrl());
        cbStatut.setValue(annonce.getStatut());

        questionsBox.getChildren().clear();
        List<String> qs = parseSimpleJsonArray(annonce.getQuestionsJson());
        qs.forEach(this::addQuestionRow);

        applyGovRegionAsync(annonce.getVille(), annonce.getLieuTexte());

        // verrouillage après participations
        confirmedCount = participationService.countConfirmedByAnnonce(annonce.getId());
        int activeCount = participationService.countActiveByAnnonce(annonce.getId());
        lockedByParticipation = activeCount > 0;

        applyLockRules();

        updatePreview();
    }

    private void applyLockRules() {
        if (current == null) return;

        if (!lockedByParticipation) {
            // pas verrouillé => spinner normal
            spPlaces.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 500, Math.max(1, current.getNbPlaces())));
            return;
        }

        // message explicite
        Alert info = new Alert(Alert.AlertType.INFORMATION);
        info.setTitle("Annonce verrouillée");
        info.setHeaderText("Des participations existent déjà.");
        info.setContentText("Certaines informations sont verrouillées (lieu, date, type, questions).");
        info.showAndWait();

        // verrouiller champs sensibles
        cbGouvernorat.setDisable(true);
        cbRegion.setDisable(true);
        dpDate.setDisable(true);
        tfHeure.setDisable(true);
        tfPointRencontre.setDisable(true);
        tfType.setDisable(true);
        questionsBox.setDisable(true);

        // places : interdiction de descendre sous confirmées
        int currentPlaces = current.getNbPlaces();
        int min = Math.max(1, confirmedCount);
        int init = Math.max(min, currentPlaces);
        spPlaces.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(min, 500, init));
    }

    private void applyGovRegionAsync(String gov, String region) {
        if (gov == null || gov.isBlank()) return;

        TunisiaLocations.governoratesAsync().thenAccept(govs -> Platform.runLater(() -> {
            if (cbGouvernorat.getItems().isEmpty()) cbGouvernorat.getItems().setAll(govs);
            if (!cbGouvernorat.getItems().contains(gov)) cbGouvernorat.getItems().add(gov);

            internalSettingGov = true;
            cbGouvernorat.setValue(gov);
            internalSettingGov = false;

            cbRegion.setDisable(true);
            cbRegion.setPromptText("Chargement...");

            TunisiaLocations.regionsAsync(gov).thenAccept(regions -> Platform.runLater(() -> {
                cbRegion.getItems().setAll(regions);
                if (region != null && !region.isBlank()) {
                    if (!cbRegion.getItems().contains(region)) cbRegion.getItems().add(region);
                    cbRegion.setValue(region);
                }
                cbRegion.setDisable(false);
                cbRegion.setPromptText("Choisir une région...");
                updatePreview();
            }));
        }));
    }

    @FXML
    private void onAddQuestion() { addQuestionRow(""); }

    private void addQuestionRow(String value) {
        TextField tf = new TextField(value);
        tf.setPromptText("Écrire une question...");

        Button remove = new Button("Supprimer");
        remove.getStyleClass().add("btnGhost");

        HBox row = new HBox(10, tf, new Region(), remove);
        HBox.setHgrow(tf, javafx.scene.layout.Priority.ALWAYS);
        HBox.setHgrow(row.getChildren().get(1), javafx.scene.layout.Priority.ALWAYS);

        remove.setOnAction(e -> questionsBox.getChildren().remove(row));
        questionsBox.getChildren().add(row);
    }

    @FXML
    private void onUploadImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choisir une image");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.webp")
        );

        File selected = chooser.showOpenDialog(tfTitre.getScene().getWindow());
        if (selected == null) return;

        try {
            Path uploadDir = Path.of(System.getProperty("user.dir"), "uploads");
            Files.createDirectories(uploadDir);

            String name = System.currentTimeMillis() + "_" + selected.getName();
            Path target = uploadDir.resolve(name);

            Files.copy(selected.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
            tfImageUrl.setText(target.toUri().toString());
        } catch (Exception ex) {
            showError("Upload image", ex.getMessage());
        }
    }

    @FXML
    private void onRemoveImage() { tfImageUrl.setText(""); }

    @FXML
    private void onSave() {
        try {
            if (!isFormValid()) {
                showError("Validation", "Certains champs obligatoires ne sont pas valides.");
                return;
            }

            // protection côté save : si verrouillé, interdire changements sensibles
            if (current != null && lockedByParticipation) {
                if (!safeEquals(cbGouvernorat.getValue(), current.getVille())
                        || !safeEquals(cbRegion.getValue(), current.getLieuTexte())
                        || !safeEquals(tfPointRencontre.getText(), current.getPointRencontre())
                        || !safeEquals(tfType.getText(), current.getTypeActivite())) {
                    showError("Verrouillé", "Impossible de modifier lieu/type après des participations.");
                    return;
                }

                // date/heure
                LocalDateTime oldDate = current.getDateSortie();
                LocalDateTime newDate = LocalDateTime.of(dpDate.getValue(), parseTimeStrict(tfHeure.getText().trim(), ""));
                if (oldDate != null && !oldDate.equals(newDate)) {
                    showError("Verrouillé", "Impossible de modifier la date/heure après des participations.");
                    return;
                }
            }

            String titre = tfTitre.getText().trim();
            String type = tfType.getText().trim();
            String gov = cbGouvernorat.getValue();
            String region = cbRegion.getValue();
            String point = tfPointRencontre.getText().trim();

            LocalDate d = dpDate.getValue();
            LocalTime t = parseTimeStrict(tfHeure.getText().trim(), "Heure invalide (HH:mm).");
            LocalDateTime dateSortie = LocalDateTime.of(d, t);

            double budget = parseDoubleStrict(tfBudget.getText(), "Budget invalide.");
            int places = spPlaces.getValue();

            // protection nb_places vs confirmées
            if (current != null && confirmedCount > 0 && places < confirmedCount) {
                showError("Validation", "Places ne peut pas être inférieur aux participations confirmées (" + confirmedCount + ").");
                return;
            }

            String desc = taDescription.getText();
            String imageUrl = tfImageUrl.getText() == null ? "" : tfImageUrl.getText().trim();
            if (imageUrl.isEmpty()) imageUrl = null;

            List<String> questions = readQuestions();
            String questionsJson = toSimpleJsonArray(questions);

            // si verrouillé, on garde les questions d'origine
            if (current != null && lockedByParticipation) {
                questionsJson = current.getQuestionsJson();
            }

            StatutAnnonceSortie statut = cbStatut.getValue();

            int userId;
            if (current != null) {
                userId = current.getUserId();
            } else {
                userId = Session.getUserId();
                if (userId <= 0) userId = DEFAULT_USER_ID;
            }

            AnnonceSortie a = new AnnonceSortie(
                    userId, titre, desc, gov, region, point, type,
                    dateSortie, budget, places, imageUrl, statut, questionsJson
            );

            if (current == null) {
                service.ajouter(a);
            } else {
                a.setId(current.getId());
                service.modifier(a);
            }

            close();
        } catch (Exception ex) {
            showError("Erreur", ex.getMessage());
        }
    }

    private boolean safeEquals(String a, String b) {
        String x = a == null ? "" : a.trim();
        String y = b == null ? "" : b.trim();
        return x.equals(y);
    }

    private boolean isFormValid() {
        if (tfTitre.getText() == null || tfTitre.getText().trim().isEmpty()) return false;
        if (tfType.getText() == null || tfType.getText().trim().isEmpty()) return false;
        if (tfPointRencontre.getText() == null || tfPointRencontre.getText().trim().isEmpty()) return false;
        if (cbGouvernorat.getValue() == null || cbGouvernorat.getValue().isBlank()) return false;
        if (cbRegion.getValue() == null || cbRegion.getValue().isBlank()) return false;
        if (dpDate.getValue() == null || dpDate.getValue().isBefore(LocalDate.now())) return false;

        try { parseTimeStrict(tfHeure.getText(), ""); } catch (Exception e) { return false; }
        try {
            double b = parseDoubleStrict(tfBudget.getText(), "");
            if (b < 0) return false;
        } catch (Exception e) { return false; }

        Integer p = spPlaces.getValue();
        return p != null && p > 0;
    }

    private void updatePreview() {
        lblPrevTitle.setText(safe(tfTitre.getText()));
        lblPrevWhere.setText("📍 " + safe(cbGouvernorat.getValue()) + " • " + safe(cbRegion.getValue()));

        String when = "🗓 ";
        try {
            if (dpDate.getValue() != null) {
                LocalTime t = parseTimeStrict(tfHeure.getText(), "");
                when += dtf.format(LocalDateTime.of(dpDate.getValue(), t));
            } else {
                when += "—";
            }
        } catch (Exception e) {
            when += "Heure invalide";
        }
        lblPrevWhen.setText(when);

        String meta = "💰 " + safe(tfBudget.getText()) + " TND"
                + "   •   👥 " + (spPlaces.getValue() == null ? "—" : spPlaces.getValue());
        lblPrevMeta.setText(meta);
    }

    private void updatePreviewImage(String url) {
        imgPreview.setImage(null);
        if (url == null || url.isBlank()) return;
        try { imgPreview.setImage(new Image(url, true)); } catch (Exception ignored) {}
    }

    private String safe(String s) {
        if (s == null) return "—";
        String t = s.trim();
        return t.isEmpty() ? "—" : t;
    }

    private List<String> readQuestions() {
        List<String> qs = new ArrayList<>();
        for (var node : questionsBox.getChildren()) {
            if (node instanceof HBox row && !row.getChildren().isEmpty() && row.getChildren().get(0) instanceof TextField tf) {
                String v = tf.getText().trim();
                if (!v.isEmpty()) qs.add(v);
            }
        }
        return qs;
    }

    private double parseDoubleStrict(String v, String msg) {
        try {
            String s = (v == null) ? "" : v.trim().replace(",", ".");
            return Double.parseDouble(s);
        } catch (Exception e) {
            throw new IllegalArgumentException(msg.isEmpty() ? "Budget invalide" : msg);
        }
    }

    private LocalTime parseTimeStrict(String hhmm, String msg) {
        String s = (hhmm == null) ? "" : hhmm.trim();
        if (!s.matches("\\d{2}:\\d{2}")) throw new IllegalArgumentException(msg.isEmpty() ? "Heure invalide" : msg);
        int h = Integer.parseInt(s.substring(0, 2));
        int m = Integer.parseInt(s.substring(3, 5));
        if (h < 0 || h > 23 || m < 0 || m > 59) throw new IllegalArgumentException(msg.isEmpty() ? "Heure invalide" : msg);
        return LocalTime.of(h, m);
    }

    private String toSimpleJsonArray(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            String s = items.get(i).replace("\\", "\\\\").replace("\"", "\\\"");
            sb.append("\"").append(s).append("\"");
            if (i < items.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    private List<String> parseSimpleJsonArray(String json) {
        List<String> out = new ArrayList<>();
        if (json == null) return out;
        String s = json.trim();
        if (!s.startsWith("[") || !s.endsWith("]")) return out;
        s = s.substring(1, s.length() - 1).trim();
        if (s.isEmpty()) return out;

        String[] parts = s.split("\",\\s*\"");
        for (String p : parts) {
            String x = p;
            if (x.startsWith("\"")) x = x.substring(1);
            if (x.endsWith("\"")) x = x.substring(0, x.length() - 1);
            x = x.replace("\\\"", "\"").replace("\\\\", "\\");
            if (!x.isEmpty()) out.add(x);
        }
        return out;
    }

    @FXML
    private void onCancel() { close(); }

    private void close() {
        Stage stage = (Stage) tfTitre.getScene().getWindow();
        stage.close();
    }

    private void showError(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(msg);
        a.showAndWait();
    }
}