package controllers;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import models.*;
import services.ParticipationAnnonceService;
import utils.Session;

import java.util.ArrayList;
import java.util.List;

public class ParticipationFormController {

    @FXML private Label lblTitreAnnonce;
    @FXML private Label lblInfo;

    @FXML private ChoiceBox<ContactPrefer> cbContactPrefer;
    @FXML private TextField tfEmail;
    @FXML private TextField tfTelephone;

    @FXML private TextArea taCommentaire;

    @FXML private VBox boxQuestions;
    @FXML private Button btnSupprimer;

    private final ParticipationAnnonceService service = new ParticipationAnnonceService();

    private AnnonceSortie annonce;
    private ParticipationAnnonce existing;
    private Runnable onChanged;

    @FXML
    public void initialize() {
        cbContactPrefer.getItems().setAll(ContactPrefer.TELEPHONE, ContactPrefer.EMAIL);
        cbContactPrefer.setValue(ContactPrefer.EMAIL);

        cbContactPrefer.setConverter(new StringConverter<>() {
            @Override public String toString(ContactPrefer object) {
                if (object == null) return "";
                return object == ContactPrefer.TELEPHONE ? "Téléphone" : "Email";
            }
            @Override public ContactPrefer fromString(String string) {
                if (string == null) return ContactPrefer.EMAIL;
                return string.toLowerCase().contains("télé") ? ContactPrefer.TELEPHONE : ContactPrefer.EMAIL;
            }
        });

        tfEmail.setDisable(true);
        tfTelephone.setDisable(false);

        cbContactPrefer.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> applyContactUI(n));

        btnSupprimer.setVisible(false);
        btnSupprimer.setManaged(false);
    }

    public void setAnnonce(AnnonceSortie annonce, Runnable onChanged) {
        this.annonce = annonce;
        this.onChanged = onChanged;

        lblTitreAnnonce.setText(annonce == null ? "Participation" : "Participer à: " + annonce.getTitre());

        if (Session.getCurrentUser() != null) {
            tfEmail.setText(Session.getCurrentUser().getEmail());
        }

        loadQuestions();
        loadExistingIfAny();
    }

    private void loadExistingIfAny() {
        if (annonce == null) return;
        int uid = Session.getUserId();
        if (uid <= 0) return;

        existing = service.findByAnnonceAndUser(annonce.getId(), uid);
        if (existing == null) {
            lblInfo.setText("Nouvelle demande de participation (EN_ATTENTE).");
            return;
        }

        lblInfo.setText("Demande existante: " + existing.getStatut().name());

        cbContactPrefer.setValue(existing.getContactPrefer() == null ? ContactPrefer.EMAIL : existing.getContactPrefer());
        applyContactUI(cbContactPrefer.getValue());

        if (existing.getContactPrefer() == ContactPrefer.TELEPHONE) {
            tfTelephone.setText(existing.getContactValue());
        } else {
            tfEmail.setText(existing.getContactValue());
        }

        taCommentaire.setText(existing.getCommentaire());
        applyAnswers(existing.getReponsesJson());

        btnSupprimer.setVisible(true);
        btnSupprimer.setManaged(true);
    }

    private void applyContactUI(ContactPrefer prefer) {
        boolean isTel = prefer == ContactPrefer.TELEPHONE;
        tfTelephone.setDisable(!isTel);
        tfEmail.setDisable(isTel);

        if (!isTel) {
            if (Session.getCurrentUser() != null) tfEmail.setText(Session.getCurrentUser().getEmail());
        }
    }

    private void loadQuestions() {
        boxQuestions.getChildren().clear();
        if (annonce == null) return;

        List<String> questions = parseSimpleJsonArray(annonce.getQuestionsJson());
        if (questions.isEmpty()) {
            Label l = new Label("Aucune question.");
            l.getStyleClass().add("hint");
            boxQuestions.getChildren().add(l);
            return;
        }

        for (int i = 0; i < questions.size(); i++) {
            String q = questions.get(i);
            Label lbl = new Label("Q" + (i + 1) + ": " + q);
            lbl.getStyleClass().add("sectionTitle");

            TextField tf = new TextField();
            tf.setPromptText("Votre réponse...");

            VBox row = new VBox(6, lbl, tf);
            boxQuestions.getChildren().add(row);
        }
    }

    private void applyAnswers(String reponsesJson) {
        List<String> answers = parseSimpleJsonArray(reponsesJson);
        int idx = 0;
        for (var node : boxQuestions.getChildren()) {
            if (node instanceof VBox row) {
                if (row.getChildren().size() >= 2 && row.getChildren().get(1) instanceof TextField tf) {
                    if (idx < answers.size()) tf.setText(answers.get(idx));
                    idx++;
                }
            }
        }
    }

    @FXML
    private void onSave() {
        if (annonce == null) return;
        int uid = Session.getUserId();
        if (uid <= 0) {
            showError("Connexion", "Utilisateur non connecté.");
            return;
        }

        ContactPrefer prefer = cbContactPrefer.getValue();
        if (prefer == null) {
            showError("Validation", "Choisir un moyen de contact.");
            return;
        }

        String contact;
        if (prefer == ContactPrefer.TELEPHONE) {
            contact = tfTelephone.getText() == null ? "" : tfTelephone.getText().trim();
            if (contact.isEmpty()) {
                showError("Validation", "Téléphone obligatoire.");
                return;
            }
        } else {
            contact = tfEmail.getText() == null ? "" : tfEmail.getText().trim();
            if (contact.isEmpty()) {
                showError("Validation", "Email obligatoire.");
                return;
            }
        }

        String commentaire = taCommentaire.getText();
        String answersJson = toSimpleJsonArray(readAnswers());

        ParticipationAnnonce p = new ParticipationAnnonce();
        p.setAnnonceId(annonce.getId());
        p.setUserId(uid);

        // si déjà confirmée -> on garde confirmée, sinon en attente
        ParticipationStatut targetStatus = ParticipationStatut.EN_ATTENTE;
        if (existing != null && existing.getStatut() == ParticipationStatut.CONFIRMEE) {
            targetStatus = ParticipationStatut.CONFIRMEE;
        }
        p.setStatut(targetStatus);

        p.setContactPrefer(prefer);
        p.setContactValue(contact);
        p.setCommentaire(commentaire);
        p.setReponsesJson(answersJson);

        ParticipationAnnonce saved = service.upsert(p);
        if (saved == null) {
            showError("Erreur", "Impossible d'enregistrer la demande.");
            return;
        }

        if (onChanged != null) onChanged.run();
        close();
    }

    @FXML
    private void onSupprimer() {
        if (existing == null) {
            close();
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmation");
        confirm.setHeaderText("Supprimer cette demande ?");
        confirm.setContentText("Cette action retire votre participation.");

        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        service.delete(existing.getId());
        if (onChanged != null) onChanged.run();
        close();
    }

    @FXML
    private void onCancel() { // IMPORTANT: appelé par le FXML
        close();
    }

    private void close() {
        Stage stage = (Stage) lblTitreAnnonce.getScene().getWindow();
        stage.close();
    }

    private void showError(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(msg);
        a.showAndWait();
    }

    private List<String> readAnswers() {
        List<String> out = new ArrayList<>();
        for (var node : boxQuestions.getChildren()) {
            if (node instanceof VBox row && row.getChildren().size() >= 2 && row.getChildren().get(1) instanceof TextField tf) {
                String v = tf.getText() == null ? "" : tf.getText().trim();
                out.add(v);
            }
        }
        return out;
    }

    private String toSimpleJsonArray(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            String s = items.get(i) == null ? "" : items.get(i);
            s = s.replace("\\", "\\\\").replace("\"", "\\\"");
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
            out.add(x);
        }
        return out;
    }
}