package com.hagydev.kentdesktop.auth;

import com.hagydev.kentdesktop.http.ApiClient;
import com.hagydev.kentdesktop.http.ApiClient.ForbiddenException;
import com.hagydev.kentdesktop.http.ApiClient.UnauthorizedException;
import com.hagydev.kentdesktop.http.SessionManager;
import com.hagydev.kentdesktop.ui.Async;
import com.hagydev.kentdesktop.ui.Errors;
import com.hagydev.kentdesktop.ui.Navigator;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Label noticeLabel;
    @FXML private Button loginButton;

    private final ApiClient apiClient = ApiClient.getInstance();

    @FXML
    public void initialize() {
        /* Los mensajes ocultos no ocupan espacio en el layout */
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
        noticeLabel.managedProperty().bind(noticeLabel.visibleProperty());
        Platform.runLater(usernameField::requestFocus);
    }

    /* Mensaje informativo, por ejemplo cuando la sesión expiró */
    public void setNotice(String message) {
        noticeLabel.setText(message);
        noticeLabel.setVisible(true);
    }

    @FXML
    private void focusPassword() {
        passwordField.requestFocus();
    }

    @FXML
    private void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Completa todos los campos");
            return;
        }

        setFormEnabled(false);
        hideError();
        noticeLabel.setVisible(false);

        /* Llamada HTTP en hilo separado para no bloquear el UI thread */
        Async.run(() -> apiClient.login(username, password), token -> {
            SessionManager.getInstance().start(token, username);
            Navigator.showMain();
        }, e -> {
            setFormEnabled(true);
            if (e instanceof UnauthorizedException) showError("Usuario o contraseña incorrectos");
            else if (e instanceof ForbiddenException) showError("El usuario está inactivo o no tiene acceso");
            else showError(Errors.describe(e));
            passwordField.requestFocus();
            passwordField.selectAll();
        });
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
    }

    private void hideError() {
        errorLabel.setVisible(false);
    }

    private void setFormEnabled(boolean enabled) {
        usernameField.setDisable(!enabled);
        passwordField.setDisable(!enabled);
        loginButton.setDisable(!enabled);
        loginButton.setText(enabled ? "Ingresar" : "Ingresando...");
    }
}
