package com.hagydev.kentdesktop.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/* Diálogos de confirmación con el estilo de la aplicación */
public final class Dialogs {

    private Dialogs() {}

    public static boolean confirm(Window owner, String header, String message, String confirmText) {
        ButtonType confirm = new ButtonType(confirmText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, confirm, cancel);
        if (owner != null) alert.initOwner(owner);
        /* Sin barra nativa (sería clara); el encabezado del diálogo ya dice qué se confirma */
        alert.initStyle(StageStyle.UNDECORATED);
        alert.setTitle("Confirmar");
        alert.setHeaderText(header);
        alert.setGraphic(null);
        alert.getDialogPane().getStylesheets().add(Navigator.stylesheet());
        alert.getDialogPane().getStyleClass().add("kent-dialog");

        return alert.showAndWait().filter(confirm::equals).isPresent();
    }
}
