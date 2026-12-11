package com.hagydev.kentdesktop.auth;

import com.hagydev.kentdesktop.http.ApiClient;
import com.hagydev.kentdesktop.http.ApiClient.UnauthorizedException;
import com.hagydev.kentdesktop.http.SessionManager;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;

    private final ApiClient apiClient = new ApiClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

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

        /* Llamada HTTP en hilo separado para no bloquear el UI thread */
        executor.submit(() -> {
            try {
                String token = apiClient.login(username, password);
                SessionManager.getInstance().setToken(token);
                Platform.runLater(this::navigateToMain);
            } catch (UnauthorizedException e) {
                Platform.runLater(() -> showError("Usuario o contraseña incorrectos"));
            } catch (Exception e) {
                Platform.runLater(() -> showError("No se pudo conectar al servidor"));
            } finally {
                Platform.runLater(() -> setFormEnabled(true));
            }
        });
    }

    private void navigateToMain() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/hagydev/kentdesktop/main.fxml"));
            Stage stage = (Stage) loginButton.getScene().getWindow();
            stage.setScene(new Scene(loader.load()));
            stage.setResizable(true);
            stage.setWidth(1000);
            stage.setHeight(700);
            stage.centerOnScreen();
        } catch (Exception e) {
            showError("Error al cargar la pantalla principal");
        }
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
        loginButton.setText(enabled ? "Ingresar" : "Cargando...");
    }
}
