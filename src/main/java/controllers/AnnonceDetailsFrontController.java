package controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import models.AnnonceSortie;
import models.ParticipationAnnonce;
import models.ParticipationStatut;
import models.StatutAnnonceSortie;
import services.ParticipationAnnonceService;
import utils.Session;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AnnonceDetailsFrontController {

    // Détails annonce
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

    // Participation (user connecté)
    @FXML private VBox boxMyParticipation; // ✅ cacher pour le créateur
    @FXML private Label lblMyParticipationInfo;
    @FXML private Button btnParticiper;
    @FXML private Button btnModifierParticipation;
    @FXML private Button btnSupprimerParticipation;

    // Demandes reçues (créateur)
    @FXML private VBox boxDemandesRecues;
    @FXML private VBox listDemandesRecues;
    @FXML private Label lblDemandesEmpty;

    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.FRANCE);
    private final ParticipationAnnonceService participationService = new ParticipationAnnonceService();

    private AnnonceSortie annonce;
    private ParticipationAnnonce existing;
    private int confirmedCount = 0;

    public void setAnnonce(AnnonceSortie a) {
        this.annonce = a;
        renderAnnonce();
        refreshAll();
    }

    private void refreshAll() {
        refreshRemainingPlaces();
        refreshMyParticipationVisibility();   // ✅ d’abord cacher si créateur
        refreshMyParticipationUI();
        refreshDemandesRecuesVisibility();
        refreshDemandesRecuesList();
    }

    private boolean isOwner() {
        return annonce != null
                && Session.getUserId() > 0
                && annonce.getUserId() == Session.getUserId();
    }

    // =========================
    // 1) AFFICHAGE ANNONCE
    // =========================
    private void renderAnnonce() {
        if (annonce == null) return;

        lblTitre.setText(safe(annonce.getTitre()));

        LocalDateTime ds = annonce.getDateSortie();
        lblDate.setText(ds == null ? "—" : dtf.format(ds));

        lblStatut.getStyleClass().removeAll("statusOpen", "statusClosed", "statusCanceled");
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

        String desc = annonce.getDescription();
        lblDesc.setText((desc == null || desc.isBlank()) ? "Aucune description." : desc);

        imgAnnonce.setImage(null);
        if (annonce.getImageUrl() != null && !annonce.getImageUrl().isBlank()) {
            try { imgAnnonce.setImage(new Image(annonce.getImageUrl(), true)); }
            catch (Exception ignored) {}
        }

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

    private void refreshRemainingPlaces() {
        if (annonce == null) return;
        confirmedCount = participationService.countConfirmedByAnnonce(annonce.getId());
        int total = annonce.getNbPlaces();
        int remaining = Math.max(0, total - confirmedCount);
        lblPlaces.setText(remaining + " / " + total);
    }

    // =========================
    // 2) PARTICIPATION (CACHÉE pour créateur)
    // =========================
    private void refreshMyParticipationVisibility() {
        if (boxMyParticipation == null) return;

        boolean show = !isOwner(); // ✅ créateur => false
        boxMyParticipation.setVisible(show);
        boxMyParticipation.setManaged(show);
    }

    private void refreshMyParticipationUI() {
        if (annonce == null) return;

        // ✅ créateur : aucune participation possible
        if (isOwner()) {
            existing = null;
            return;
        }

        int uid = Session.getUserId();
        if (uid <= 0) {
            existing = null;
            lblMyParticipationInfo.setText("Connecte-toi pour participer.");
            setBtnState(false, false, false);
            return;
        }

        existing = participationService.findByAnnonceAndUser(annonce.getId(), uid);

        int total = annonce.getNbPlaces();
        int remaining = Math.max(0, total - confirmedCount);

        if (existing == null) {
            if (remaining <= 0) {
                lblMyParticipationInfo.setText("Complet (plus de places).");
                setBtnState(true, false, false);
                btnParticiper.setDisable(true);
            } else {
                lblMyParticipationInfo.setText("Aucune demande de participation.");
                setBtnState(true, false, false);
                btnParticiper.setDisable(false);
            }
        } else {
            String contact = (existing.getContactPrefer() == null) ? "—" : existing.getContactPrefer().name();
            String st = (existing.getStatut() == null) ? "—" : existing.getStatut().name();
            lblMyParticipationInfo.setText("Statut: " + st + " | Contact: " + contact);
            setBtnState(false, true, true);
        }
    }

    private void setBtnState(boolean showParticiper, boolean showModifier, boolean showSupprimer) {
        btnParticiper.setVisible(showParticiper);
        btnParticiper.setManaged(showParticiper);

        btnModifierParticipation.setVisible(showModifier);
        btnModifierParticipation.setManaged(showModifier);

        btnSupprimerParticipation.setVisible(showSupprimer);
        btnSupprimerParticipation.setManaged(showSupprimer);
    }

    @FXML
    private void onParticiper() {
        if (isOwner()) return;
        openParticipationForm();
    }

    @FXML
    private void onModifierParticipation() {
        if (isOwner()) return;
        openParticipationForm();
    }

    private void openParticipationForm() {
        if (annonce == null) return;

        if (Session.getUserId() <= 0) {
            showError("Connexion", "Utilisateur non connecté.");
            return;
        }

        if (isOwner()) {
            showError("Participation", "Le créateur ne peut pas participer à sa propre annonce.");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/participation_form.fxml"));
            Parent root = loader.load();

            ParticipationFormController controller = loader.getController();
            controller.setAnnonce(annonce, this::refreshAll);

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Participation");
            Scene scene = new Scene(root, 900, 720);
            scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();

            refreshAll();
        } catch (Exception ex) {
            showError("Erreur", "Impossible d'ouvrir la participation", ex.getMessage());
        }
    }

    @FXML
    private void onSupprimerParticipation() {
        if (isOwner()) return;
        if (existing == null) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmation");
        confirm.setHeaderText("Supprimer votre demande ?");
        confirm.setContentText("Cette action retire votre participation.");

        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        participationService.delete(existing.getId());
        existing = null;
        refreshAll();
    }

    // =========================
    // 3) DEMANDES RECUES (CREATEUR)
    // =========================
    private void refreshDemandesRecuesVisibility() {
        boolean show = isOwner();
        if (boxDemandesRecues != null) {
            boxDemandesRecues.setVisible(show);
            boxDemandesRecues.setManaged(show);
        }
    }

    private void refreshDemandesRecuesList() {
        if (annonce == null) return;
        if (!isOwner()) return;

        listDemandesRecues.getChildren().clear();

        List<ParticipationAnnonce> demandes = participationService.findAllByAnnonce(annonce.getId());

        if (demandes == null || demandes.isEmpty()) {
            lblDemandesEmpty.setVisible(true);
            lblDemandesEmpty.setManaged(true);
            return;
        }

        lblDemandesEmpty.setVisible(false);
        lblDemandesEmpty.setManaged(false);

        int total = annonce.getNbPlaces();
        int remaining = Math.max(0, total - confirmedCount);

        for (ParticipationAnnonce p : demandes) {
            VBox card = new VBox(8);
            card.getStyleClass().add("card");
            card.setPadding(new Insets(12));

            String userLine = safe(p.getUserPrenom()) + " " + safe(p.getUserNom()) + " (" + safe(p.getUserEmail()) + ")";
            Label lblUser = new Label(userLine);
            lblUser.getStyleClass().add("sectionTitle");

            Label lblMeta = new Label(
                    "Statut: " + (p.getStatut() == null ? "—" : p.getStatut().name()) +
                            " | Contact: " + (p.getContactPrefer() == null ? "—" : p.getContactPrefer().name()) +
                            " | Valeur: " + safe(p.getContactValue())
            );
            lblMeta.getStyleClass().add("hint");

            String com = p.getCommentaire();
            Label lblCom = new Label((com == null || com.isBlank()) ? "Commentaire: —" : "Commentaire: " + com);
            lblCom.setWrapText(true);

            VBox boxAnswers = new VBox(4);
            List<String> answers = parseSimpleJsonArray(p.getReponsesJson());
            if (answers.isEmpty()) {
                Label l = new Label("Réponses: —");
                l.getStyleClass().add("hint");
                boxAnswers.getChildren().add(l);
            } else {
                Label t = new Label("Réponses:");
                t.getStyleClass().add("hint");
                boxAnswers.getChildren().add(t);
                for (String ans : answers) {
                    Label a = new Label("• " + ans);
                    a.setWrapText(true);
                    boxAnswers.getChildren().add(a);
                }
            }

            Button btnAccepter = new Button("Accepter");
            btnAccepter.getStyleClass().add("btnPrimary");

            Button btnRefuser = new Button("Refuser");
            btnRefuser.getStyleClass().add("btnDanger");

            boolean alreadyConfirmed = p.getStatut() == ParticipationStatut.CONFIRMEE;
            btnAccepter.setDisable(alreadyConfirmed || remaining <= 0);

            btnAccepter.setOnAction(e -> {
                refreshRemainingPlaces();
                int rem = Math.max(0, annonce.getNbPlaces() - confirmedCount);
                if (rem <= 0 && p.getStatut() != ParticipationStatut.CONFIRMEE) {
                    showError("Places", "Plus de places disponibles.");
                    return;
                }
                participationService.setStatut(p.getId(), ParticipationStatut.CONFIRMEE);
                refreshAll();
            });

            btnRefuser.setOnAction(e -> {
                participationService.setStatut(p.getId(), ParticipationStatut.REFUSEE);
                refreshAll();
            });

            HBox actions = new HBox(10, btnAccepter, btnRefuser);

            card.getChildren().addAll(lblUser, lblMeta, lblCom, boxAnswers, actions);
            listDemandesRecues.getChildren().add(card);
        }
    }

    // =========================
    // CLOSE
    // =========================
    @FXML
    private void onClose() {
        Stage stage = (Stage) lblTitre.getScene().getWindow();
        stage.close();
    }

    // Utils
    private String safe(String s) {
        return (s == null || s.isBlank()) ? "—" : s;
    }

    private void showError(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(msg);
        a.showAndWait();
    }

    private void showError(String title, String header, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(header);
        a.setContentText(msg);
        a.showAndWait();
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