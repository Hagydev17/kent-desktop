package com.hagydev.kentdesktop.main;

import com.hagydev.kentdesktop.http.SessionManager;
import com.hagydev.kentdesktop.ui.Dialogs;
import com.hagydev.kentdesktop.ui.Navigator;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.net.URL;

/*
 * Pantalla principal: sidebar + área central. Cada botón del menú tiene en
 * userData el nombre de su vista (views/<nombre>.fxml), que se carga dentro
 * del área central sin abrir ventanas nuevas.
 */
public class MainController {

    private static final String VIEWS = "/com/hagydev/kentdesktop/views/";

    @FXML private StackPane contentArea;
    @FXML private VBox navMenu;
    @FXML private Label userLabel;
    @FXML private Label userInitial;

    @FXML
    public void initialize() {
        String userName = SessionManager.getInstance().getUserName();
        userLabel.setText(userName == null ? "" : userName);
        userInitial.setText(userName == null || userName.isEmpty() ? "?" : userName.substring(0, 1).toUpperCase());
        navigate("dashboard");
    }

    @FXML
    private void handleNav(ActionEvent event) {
        Button button = (Button) event.getSource();
        navigate((String) button.getUserData());
    }

    /* Carga una vista nueva en cada visita para mostrar siempre datos frescos */
    private void navigate(String view) {
        try {
            URL location = getClass().getResource(VIEWS + view + ".fxml");
            if (location == null) throw new IllegalStateException("No existe la vista " + view);
            Parent root = FXMLLoader.load(location);
            contentArea.getChildren().setAll(root);
            markActive(view);
        } catch (Exception e) {
            e.printStackTrace();
            Label error = new Label("No se pudo cargar el módulo \"" + view + "\": " + e.getMessage());
            error.getStyleClass().addAll("notice", "notice-error");
            error.setWrapText(true);
            contentArea.getChildren().setAll(error);
        }
    }

    private void markActive(String view) {
        for (Node node : navMenu.getChildren()) {
            node.getStyleClass().remove("active");
            if (view.equals(node.getUserData())) node.getStyleClass().add("active");
        }
    }

    @FXML
    private void handleLogout() {
        boolean confirmed = Dialogs.confirm(contentArea.getScene().getWindow(),
                "¿Cerrar sesión?", "Tendrás que volver a ingresar tu usuario y contraseña.", "Cerrar sesión");
        if (!confirmed) return;
        SessionManager.getInstance().clear();
        Navigator.showLogin(null);
    }
}
