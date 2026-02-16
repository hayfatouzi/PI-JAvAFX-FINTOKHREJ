package controllers;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import models.AppUser;
import services.UserService;
import utils.Session;

public class LoginController {

    @FXML private TextField tfEmail;
    @FXML private PasswordField pfPassword;
    @FXML private Label lblError;

    private final UserService userService = new UserService();

    @FXML
    public void initialize() {
        lblError.setVisible(false);
    }

    @FXML
    private void onLogin(ActionEvent e) {
        String email = tfEmail.getText() == null ? "" : tfEmail.getText().trim().toLowerCase();
        String pwd = pfPassword.getText() == null ? "" : pfPassword.getText();

        if (email.isEmpty() || pwd.isEmpty()) {
            showError("Email et mot de passe obligatoires.");
            return;
        }

        AppUser user = userService.login(email, pwd);
        if (user == null) {
            showError("Identifiants invalides.");
            return;
        }

        Session.setCurrentUser(user);

        String target = user.isAdmin()
                ? "/views/liste_annonces.fxml"
                : "/views/front_liste_annonces.fxml";

        try {
            Stage stage = (Stage) tfEmail.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource(target));
            Scene scene = new Scene(root, 1100, 650);
            scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());
            stage.setTitle(user.isAdmin() ? "Fin Tokhroj • Backoffice" : "Fin Tokhroj • Front");
            stage.setScene(scene);
            stage.show();
        } catch (Exception ex) {
            ex.printStackTrace();
            showError("Erreur ouverture écran.");
        }
    }

    private void showError(String msg) {
        lblError.setText(msg);
        lblError.setVisible(true);
    }
}