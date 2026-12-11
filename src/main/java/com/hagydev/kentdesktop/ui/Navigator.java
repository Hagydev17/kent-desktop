package com.hagydev.kentdesktop.ui;

import com.hagydev.kentdesktop.auth.LoginController;
import com.hagydev.kentdesktop.http.SessionManager;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

/* Cambia entre la pantalla de login y la principal sobre el mismo Stage */
public final class Navigator {

    private static final String BASE = "/com/hagydev/kentdesktop/";

    private static Stage stage;

    private Navigator() {}

    public static void init(Stage primaryStage) {
        stage = primaryStage;
    }

    /* URL de la hoja de estilos global, para escenas y diálogos */
    public static String stylesheet() {
        return Objects.requireNonNull(Navigator.class.getResource(BASE + "styles.css")).toExternalForm();
    }

    /* notice: mensaje opcional a mostrar en el login (por ejemplo "sesión expirada") */
    public static void showLogin(String notice) {
        FXMLLoader loader = loader("login.fxml");
        Parent root = load(loader);
        if (notice != null) ((LoginController) loader.getController()).setNotice(notice);

        WindowChrome.of(stage).restore();
        stage.setMinWidth(0);
        stage.setMinHeight(0);
        stage.setScene(scene(root));
        stage.setResizable(false);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    public static void showMain() {
        Parent root = load(loader("main.fxml"));
        stage.setScene(scene(root, 1240, 780));
        stage.setResizable(true);
        stage.setMinWidth(1024);
        stage.setMinHeight(660);
        stage.centerOnScreen();
    }

    /* Llamado cuando la API responde 401: limpia la sesión una sola vez y vuelve al login */
    public static void sessionExpired() {
        if (!SessionManager.getInstance().isAuthenticated()) return;
        SessionManager.getInstance().clear();
        showLogin("Tu sesión expiró. Vuelve a iniciar sesión.");
    }

    private static FXMLLoader loader(String fxml) {
        return new FXMLLoader(Navigator.class.getResource(BASE + fxml));
    }

    private static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar " + loader.getLocation(), e);
        }
    }

    /* Cada escena lleva la barra de título propia y el redimensionado por bordes */
    private static Scene scene(Parent content) {
        return decorate(new Scene(WindowChrome.of(stage).wrap(content)));
    }

    private static Scene scene(Parent content, double width, double height) {
        return decorate(new Scene(WindowChrome.of(stage).wrap(content), width, height));
    }

    private static Scene decorate(Scene scene) {
        scene.getStylesheets().add(stylesheet());
        WindowChrome.of(stage).installResize(scene);
        return scene;
    }
}
