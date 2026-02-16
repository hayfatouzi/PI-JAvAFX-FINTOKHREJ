package controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import models.AnnonceSortie;
import models.StatutAnnonceSortie;
import services.AnnonceSortieService;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AnnonceDetailsController {

    @FXML private Label lblTitre;
    @FXML private Label lblDate;
    @FXML private Label lblStatut;

    @FXML private StackPane imageBox;
    @FXML private ImageView imgAnnonce;

    @FXML private Label lblGov;
    @FXML private Label lblRegion;
    @FXML private Label lblPoint;
    @FXML private Label lblType;
    @FXML private Label lblBudget;
    @FXML private Label lblPlaces;
    @FXML private Label lblDesc;

    @FXML private VBox questionsBox;

    private final AnnonceSortieService service = new AnnonceSortieService();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.FRANCE);

    private AnnonceSortie annonce;
    private Runnable onChanged;

    public void setOnChanged(Runnable r) { this.onChanged = r; }

    public void setAnnonce(AnnonceSortie a) {
        this.annonce = a;
        render();
    }

    private void render() {
        if (annonce == null) return;

        lblTitre.setText(safe(annonce.getTitre()));
        lblDate.setText(annonce.getDateSortie() == null ? "—" : dtf.format(annonce.getDateSortie()));

        lblStatut.getStyleClass().clear();
        lblStatut.getStyleClass().add("statusPill");
        StatutAnnonceSortie st = annonce.getStatut();
        lblStatut.setText(st == null ? "—" : st.name());
        if (st == StatutAnnonceSortie.OUVERTE) lblStatut.getStyleClass().add("statusOpen");
        if (st == StatutAnnonceSortie.CLOTUREE) lblStatut.getStyleClass().add("statusClosed");
        if (st == StatutAnnonceSortie.ANNULEE) lblStatut.getStyleClass().add("statusCanceled");

        lblGov.setText(safe(annonce.getVille()));
        lblRegion.setText(safe(annonce.getLieuTexte()));
        lblPoint.setText(safe(annonce.getPointRencontre()));
        lblType.setText(safe(annonce.getTypeActivite()));
        lblBudget.setText(String.valueOf(annonce.getBudgetMax()));
        lblPlaces.setText(String.valueOf(annonce.getNbPlaces()));

        String desc = annonce.getDescription();
        lblDesc.setText((desc == null || desc.isBlank()) ? "Aucune description." : desc);

        // Image optionnelle
        imgAnnonce.setImage(null);
        if (annonce.getImageUrl() != null && !annonce.getImageUrl().isBlank()) {
            try {
                imgAnnonce.setImage(new Image(annonce.getImageUrl(), true));
            } catch (Exception ignored) {}
        }

        // Questions optionnelles
        questionsBox.getChildren().clear();
        List<String> qs = parseSimpleJsonArray(annonce.getQuestionsJson());
        if (qs.isEmpty()) {
            Label l = new Label("Aucune question.");
            l.getStyleClass().add("hint");
            questionsBox.getChildren().add(l);
        } else {
            for (String q : qs) {
                Label l = new Label("• " + q);
                l.setWrapText(true);
                questionsBox.getChildren().add(l);
            }
        }
    }

    @FXML
    private void onClose() {
        close();
    }

    @FXML
    private void onDelete() {
        if (annonce == null) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmation");
        confirm.setHeaderText("Supprimer cette annonce ?");
        confirm.setContentText(annonce.getTitre());

        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            service.supprimer(annonce);
            if (onChanged != null) onChanged.run();
            close();
        }
    }

    @FXML
    private void onEdit() {
        if (annonce == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/annonce_form.fxml"));
            Parent root = loader.load();

            AnnonceFormController controller = loader.getController();
            controller.setAnnonce(annonce);

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Modifier l'annonce");
            Scene scene = new Scene(root, 820, 700);
            scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();

            // reload depuis DB (simple)
            annonce = service.recuperer().stream()
                    .filter(x -> x.getId() == annonce.getId())
                    .findFirst()
                    .orElse(annonce);

            render();
            if (onChanged != null) onChanged.run();

        } catch (Exception ex) {
            Alert a = new Alert(Alert.AlertType.ERROR);
            a.setTitle("Erreur");
            a.setHeaderText("Impossible d'ouvrir la modification");
            a.setContentText(ex.getMessage());
            a.showAndWait();
        }
    }

    private void close() {
        Stage stage = (Stage) lblTitre.getScene().getWindow();
        stage.close();
    }

    private String safe(String s) {
        return (s == null || s.isBlank()) ? "—" : s;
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
}