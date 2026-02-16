package controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import models.AnnonceSortie;
import models.StatutAnnonceSortie;
import services.AnnonceSortieService;
import utils.Session;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class FrontListeAnnoncesController {

    @FXML private HBox cardsContainer;
    @FXML private ScrollPane spCards;
    @FXML private TextField tfSearch;

    @FXML private Label lblTotal;
    @FXML private Label lblOpen;
    @FXML private Label lblNextDate;

    private final AnnonceSortieService service = new AnnonceSortieService();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.FRANCE);

    @FXML
    public void initialize() {
        refresh();
    }

    @FXML
    private void onSearch() {
        refresh();
    }

    // Si ton FXML a un bouton "Ajouter" côté front
    @FXML
    private void onAjouter() {
        openForm(null);
    }

    // Si ton FXML a un bouton "Déconnexion"
    @FXML
    private void onLogout() {
        Session.clear();
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/login.fxml"));
            Parent root = loader.load();
            Stage stage = (Stage) cardsContainer.getScene().getWindow();
            Scene scene = new Scene(root, 900, 720);
            scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
            stage.setScene(scene);
            stage.setTitle("Login");
        } catch (Exception ex) {
            showError("Erreur", "Impossible d'ouvrir le login", ex.getMessage());
        }
    }

    private void refresh() {
        List<AnnonceSortie> annonces = service.recuperer();

        String q = tfSearch == null ? "" : tfSearch.getText().trim().toLowerCase();
        if (!q.isEmpty()) {
            annonces = annonces.stream()
                    .filter(a ->
                            contains(a.getTitre(), q)
                                    || contains(a.getVille(), q)
                                    || contains(a.getLieuTexte(), q)
                                    || contains(a.getPointRencontre(), q)
                                    || contains(a.getTypeActivite(), q)
                                    || (a.getStatut() != null && a.getStatut().name().toLowerCase().contains(q))
                    )
                    .collect(Collectors.toList());
        }

        lblTotal.setText(String.valueOf(annonces.size()));
        long openCount = annonces.stream().filter(a -> a.getStatut() == StatutAnnonceSortie.OUVERTE).count();
        lblOpen.setText(String.valueOf(openCount));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = annonces.stream()
                .map(AnnonceSortie::getDateSortie)
                .filter(d -> d != null && d.isAfter(now))
                .min(Comparator.naturalOrder())
                .orElse(null);
        lblNextDate.setText(next == null ? "—" : dtf.format(next));

        cardsContainer.getChildren().clear();
        for (AnnonceSortie a : annonces) {
            cardsContainer.getChildren().add(createCard(a));
        }

        double cardWidth = 340;
        double gap = 14;
        double padding = 20;
        double pref = padding + annonces.size() * (cardWidth + gap);
        cardsContainer.setPrefWidth(Math.max(pref, spCards.getWidth() - 5));
    }

    private boolean contains(String field, String q) {
        return field != null && field.toLowerCase().contains(q);
    }

    private VBox createCard(AnnonceSortie a) {
        StackPane imageBox = new StackPane();
        imageBox.setPrefSize(320, 160);
        imageBox.getStyleClass().add("imgBox");

        if (a.getImageUrl() != null && !a.getImageUrl().isBlank()) {
            try {
                ImageView img = new ImageView(new Image(a.getImageUrl(), true));
                img.setFitWidth(320);
                img.setFitHeight(160);
                img.setPreserveRatio(false);
                img.setSmooth(true);
                imageBox.getChildren().add(img);
            } catch (Exception ignored) {}
        } else {
            Label noImg = new Label("Aucune image");
            noImg.getStyleClass().add("hint");
            imageBox.getChildren().add(noImg);
        }

        Label titre = new Label(safe(a.getTitre()));
        titre.getStyleClass().add("cardTitle");

        Label statut = new Label(a.getStatut() == null ? "—" : a.getStatut().name());
        statut.getStyleClass().add("statusPill");
        if (a.getStatut() == StatutAnnonceSortie.OUVERTE) statut.getStyleClass().add("statusOpen");
        if (a.getStatut() == StatutAnnonceSortie.CLOTUREE) statut.getStyleClass().add("statusClosed");
        if (a.getStatut() == StatutAnnonceSortie.ANNULEE) statut.getStyleClass().add("statusCanceled");

        HBox header = new HBox(10, titre, new Region(), statut);
        HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);

        Label meta = new Label(
                "Gouvernorat: " + safe(a.getVille()) + "\n" +
                        "Région: " + safe(a.getLieuTexte()) + "\n" +
                        "Point: " + safe(a.getPointRencontre()) + "\n" +
                        "Type: " + safe(a.getTypeActivite()) + "\n" +
                        "Date: " + (a.getDateSortie() == null ? "—" : dtf.format(a.getDateSortie()))
        );
        meta.getStyleClass().add("cardMeta");

        VBox card = new VBox(10, imageBox, header, meta);
        card.getStyleClass().add("card");
        card.setMinWidth(340);

        // ✅ Actions UNIQUEMENT pour le créateur
        int uid = Session.getUserId();
        boolean isOwner = uid > 0 && a.getUserId() == uid;

        if (isOwner) {
            Button btnModifier = new Button("Modifier");
            btnModifier.getStyleClass().add("btn");

            Button btnSupprimer = new Button("Supprimer");
            btnSupprimer.getStyleClass().add("btnDanger");

            // empêcher le clic sur le bouton d’ouvrir les détails
            btnModifier.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> e.consume());
            btnSupprimer.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> e.consume());

            btnModifier.setOnAction(e -> openForm(a));
            btnSupprimer.setOnAction(e -> supprimerAnnonce(a));

            HBox actions = new HBox(10, btnModifier, btnSupprimer);
            card.getChildren().add(actions);
        }

        // clic carte => détails
        card.setOnMouseClicked(e -> openDetails(a));

        return card;
    }

    private void supprimerAnnonce(AnnonceSortie a) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmation");
        confirm.setHeaderText("Supprimer cette annonce ?");
        confirm.setContentText(a.getTitre());

        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            service.supprimer(a);
            refresh();
        }
    }

    private void openForm(AnnonceSortie annonce) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/annonce_form.fxml"));
            Parent root = loader.load();

            AnnonceFormController controller = loader.getController();
            controller.setAnnonce(annonce);

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(annonce == null ? "Ajouter une annonce" : "Modifier une annonce");
            Scene scene = new Scene(root, 820, 700);
            scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();

            refresh();
        } catch (Exception ex) {
            showError("Erreur", "Impossible d'ouvrir le formulaire", ex.getMessage());
        }
    }

    private void openDetails(AnnonceSortie annonce) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/annonce_details_front.fxml"));
            Parent root = loader.load();

            AnnonceDetailsFrontController controller = loader.getController();
            controller.setAnnonce(annonce);

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Détails de l'annonce");
            Scene scene = new Scene(root, 900, 720);
            scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();
        } catch (Exception ex) {
            showError("Erreur", "Impossible d'ouvrir les détails", ex.getMessage());
        }
    }

    private String safe(String s) {
        return (s == null || s.isBlank()) ? "—" : s;
    }

    private void showError(String title, String header, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(header);
        a.setContentText(msg);
        a.showAndWait();
    }
}