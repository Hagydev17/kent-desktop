package com.hagydev.kentdesktop.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

/* Controlador de titlebar.fxml: arrastre, doble clic y botones de ventana */
public class TitleBarController {

    @FXML private HBox dragArea;
    @FXML private Label titleLabel;
    @FXML private Button maximizeButton;
    @FXML private Region maximizeIcon;

    private WindowChrome chrome;

    /* Desplazamiento entre el cursor y la esquina de la ventana al iniciar el arrastre */
    private double offsetX;
    private double offsetY;

    void attach(WindowChrome chrome) {
        this.chrome = chrome;
        Stage stage = chrome.stage();

        titleLabel.textProperty().bind(stage.titleProperty());
        /* Ventanas de tamaño fijo (login) no muestran el botón de maximizar */
        maximizeButton.visibleProperty().bind(stage.resizableProperty());
        maximizeButton.managedProperty().bind(stage.resizableProperty());

        chrome.maximizedProperty().addListener((obs, old, max) -> updateMaximizeIcon(max));
        updateMaximizeIcon(chrome.isMaximized());

        dragArea.setOnMousePressed(event -> {
            if (event.getButton() != MouseButton.PRIMARY) return;
            offsetX = event.getScreenX() - stage.getX();
            offsetY = event.getScreenY() - stage.getY();
        });

        dragArea.setOnMouseDragged(event -> {
            if (event.getButton() != MouseButton.PRIMARY) return;
            if (chrome.isMaximized()) {
                /* Al arrastrar una ventana maximizada se restaura bajo el cursor, como en Windows */
                double ratio = event.getSceneX() / stage.getWidth();
                chrome.restore();
                offsetX = stage.getWidth() * ratio;
                offsetY = event.getSceneY();
            }
            stage.setX(event.getScreenX() - offsetX);
            stage.setY(event.getScreenY() - offsetY);
        });

        /* Soltar con el cursor en el borde superior de la pantalla = maximizar */
        dragArea.setOnMouseReleased(event -> {
            if (event.getButton() == MouseButton.PRIMARY) chrome.afterDrag(event.getScreenX(), event.getScreenY());
        });

        dragArea.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && stage.isResizable()) {
                chrome.toggleMaximize();
            }
        });
    }

    private void updateMaximizeIcon(boolean maximized) {
        maximizeIcon.getStyleClass().removeAll("icon-maximize", "icon-restore");
        maximizeIcon.getStyleClass().add(maximized ? "icon-restore" : "icon-maximize");
    }

    @FXML
    private void handleMinimize() {
        chrome.stage().setIconified(true);
    }

    @FXML
    private void handleMaximize() {
        chrome.toggleMaximize();
    }

    @FXML
    private void handleClose() {
        chrome.stage().close();
    }
}
