package services;

import models.AnnonceSortie;
import models.StatutAnnonceSortie;
import org.junit.jupiter.api.*;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class AnnonceSortieServiceTest {

    static AnnonceSortieService service;
    static int createdId;

    @BeforeAll
    static void setup() {
        service = new AnnonceSortieService();
        createdId = 0;
    }

    private static int getLastIdOrCreate() {
        if (createdId > 0) return createdId;

        List<AnnonceSortie> annonces = service.recuperer();
        if (!annonces.isEmpty()) {
            createdId = annonces.get(annonces.size() - 1).getId(); // dernier
            return createdId;
        }

        AnnonceSortie a = new AnnonceSortie(
                1,
                "Annonce Auto " + System.currentTimeMillis(),
                "Créée automatiquement pour test",
                "Tunis",
                "Centre-ville",
                "Coffee",
                LocalDateTime.now().plusDays(1),
                20.0,
                3,
                null,
                StatutAnnonceSortie.OUVERTE,
                null
        );
        service.ajouter(a);
        createdId = a.getId();
        return createdId;
    }

    @Order(1)
    @Test
    void AjouterTest() {
        AnnonceSortie a = new AnnonceSortie(
                1,
                "Annonce JUnit " + System.currentTimeMillis(),
                "Description test",
                "Tunis",
                "Centre-ville",
                "Coffee",
                LocalDateTime.now().plusDays(1),
                20.0,
                3,
                null,
                StatutAnnonceSortie.OUVERTE,
                null
        );

        service.ajouter(a);
        createdId = a.getId();

        assertTrue(createdId > 0, "ID doit être généré après INSERT");

        List<AnnonceSortie> annonces = service.recuperer();
        assertFalse(annonces.isEmpty());
        assertTrue(annonces.stream().anyMatch(x -> x.getId() == createdId));
    }

    @Order(2)
    @Test
    void ModifierTest() {
        int id = getLastIdOrCreate();

        AnnonceSortie aMod = new AnnonceSortie(
                id,
                1,
                "Titre modifié",
                "Description modifiée",
                "Tunis",
                "Lac 2",
                "Restaurant",
                LocalDateTime.now().plusDays(2),
                99.0,
                5,
                null,
                StatutAnnonceSortie.CLOTUREE,
                null
        );

        service.modifier(aMod);

        List<AnnonceSortie> annonces = service.recuperer();
        boolean resultat = annonces.stream().anyMatch(x ->
                x.getId() == id && "Titre modifié".equals(x.getTitre())
        );

        assertTrue(resultat, "Le titre modifié doit être visible après UPDATE");
    }

    @Order(3)
    @Test
    void SupprimerTest() {
        int id = getLastIdOrCreate();

        AnnonceSortie aDel = new AnnonceSortie();
        aDel.setId(id);
        service.supprimer(aDel);

        List<AnnonceSortie> annonces = service.recuperer();
        assertFalse(annonces.stream().anyMatch(x -> x.getId() == id));
    }
}