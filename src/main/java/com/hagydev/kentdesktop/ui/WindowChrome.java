package com.hagydev.kentdesktop.ui;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/*
 * "Marco" de la ventana para un Stage UNDECORATED: barra de título propia,
 * redimensionado desde los bordes y maximizado.
 *
 * El maximizado se hace a mano (ajustando la ventana al área visible de la
 * pantalla) porque Stage.setMaximized en una ventana sin decoración cubre
 * también la barra de tareas de Windows.
 */
public final class WindowChrome {

    private static final String KEY = WindowChrome.class.getName();
    /* Grosor en px de la zona sensible al redimensionado en cada borde */
    private static final double EDGE = 6;

    private final Stage stage;
    private final ReadOnlyBooleanWrapper maximized = new ReadOnlyBooleanWrapper(false);
    /* Posición y tamaño antes de maximizar */
    private Rectangle2D restoreBounds;

    /* Estado del redimensionado en curso */
    private Cursor resizeCursor = Cursor.DEFAULT;
    private double startX, startY, startWidth, startHeight, startScreenX, startScreenY;

    private WindowChrome(Stage stage) {
        this.stage = stage;
    }

    /* Una instancia por Stage, guardada en sus propiedades */
    public static WindowChrome of(Stage stage) {
        return (WindowChrome) stage.getProperties().computeIfAbsent(KEY, key -> new WindowChrome(stage));
    }

    Stage stage() {
        return stage;
    }

    /* Envuelve el contenido con la barra de título */
    public Parent wrap(Parent content) {
        FXMLLoader loader = new FXMLLoader(WindowChrome.class.getResource("/com/hagydev/kentdesktop/titlebar.fxml"));
        Parent titleBar;
        try {
            titleBar = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ((TitleBarController) loader.getController()).attach(this);

        BorderPane root = new BorderPane(content);
        root.setTop(titleBar);
        root.getStyleClass().add("window-root");
        return root;
    }

    /* Redimensionado desde los bordes; se instala en cada escena nueva */
    public void installResize(Scene scene) {
        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event ->
                scene.setCursor(canResize() ? cursorAt(scene, event.getSceneX(), event.getSceneY()) : Cursor.DEFAULT));

        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (!canResize() || event.getButton() != MouseButton.PRIMARY) return;
            Cursor cursor = cursorAt(scene, event.getSceneX(), event.getSceneY());
            if (cursor == Cursor.DEFAULT) return;
            resizeCursor = cursor;
            startX = stage.getX();
            startY = stage.getY();
            startWidth = stage.getWidth();
            startHeight = stage.getHeight();
            startScreenX = event.getScreenX();
            startScreenY = event.getScreenY();
            event.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (resizeCursor == Cursor.DEFAULT) return;
            resize(event.getScreenX() - startScreenX, event.getScreenY() - startScreenY);
            event.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (resizeCursor == Cursor.DEFAULT) return;
            resizeCursor = Cursor.DEFAULT;
            event.consume();
        });
    }

    private boolean canResize() {
        return stage.isResizable() && !isMaximized();
    }

    private Cursor cursorAt(Scene scene, double x, double y) {
        boolean left = x < EDGE;
        boolean right = x > scene.getWidth() - EDGE;
        boolean top = y < EDGE;
        boolean bottom = y > scene.getHeight() - EDGE;
        if (top && left) return Cursor.NW_RESIZE;
        if (top && right) return Cursor.NE_RESIZE;
        if (bottom && left) return Cursor.SW_RESIZE;
        if (bottom && right) return Cursor.SE_RESIZE;
        if (left) return Cursor.W_RESIZE;
        if (right) return Cursor.E_RESIZE;
        if (top) return Cursor.N_RESIZE;
        if (bottom) return Cursor.S_RESIZE;
        return Cursor.DEFAULT;
    }

    private void resize(double dx, double dy) {
        Cursor c = resizeCursor;
        double minWidth = Math.max(stage.getMinWidth(), 200);
        double minHeight = Math.max(stage.getMinHeight(), 120);

        if (c == Cursor.E_RESIZE || c == Cursor.NE_RESIZE || c == Cursor.SE_RESIZE) {
            stage.setWidth(Math.max(minWidth, startWidth + dx));
        }
        if (c == Cursor.W_RESIZE || c == Cursor.NW_RESIZE || c == Cursor.SW_RESIZE) {
            double width = Math.max(minWidth, startWidth - dx);
            stage.setX(startX + startWidth - width);
            stage.setWidth(width);
        }
        if (c == Cursor.S_RESIZE || c == Cursor.SE_RESIZE || c == Cursor.SW_RESIZE) {
            stage.setHeight(Math.max(minHeight, startHeight + dy));
        }
        if (c == Cursor.N_RESIZE || c == Cursor.NE_RESIZE || c == Cursor.NW_RESIZE) {
            double height = Math.max(minHeight, startHeight - dy);
            stage.setY(startY + startHeight - height);
            stage.setHeight(height);
        }
    }

    /* ===================== Maximizar / restaurar ===================== */

    public ReadOnlyBooleanProperty maximizedProperty() {
        return maximized.getReadOnlyProperty();
    }

    public boolean isMaximized() {
        return maximized.get();
    }

    public void toggleMaximize() {
        if (isMaximized()) restore();
        else maximize();
    }

    public void maximize() {
        if (isMaximized() || !stage.isResizable()) return;
        restoreBounds = new Rectangle2D(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight());
        Rectangle2D area = currentScreen().getVisualBounds();
        stage.setX(area.getMinX());
        stage.setY(area.getMinY());
        stage.setWidth(area.getWidth());
        stage.setHeight(area.getHeight());
        maximized.set(true);
    }

    public void restore() {
        if (!isMaximized()) return;
        maximized.set(false);
        if (restoreBounds != null) {
            stage.setX(restoreBounds.getMinX());
            stage.setY(restoreBounds.getMinY());
            stage.setWidth(restoreBounds.getWidth());
            stage.setHeight(restoreBounds.getHeight());
        }
    }

    /* Después de arrastrar: maximiza si se soltó arriba; evita que la barra quede fuera de la pantalla */
    void afterDrag(double screenX, double screenY) {
        Rectangle2D area = screenAt(screenX, screenY).getVisualBounds();
        if (stage.isResizable() && screenY <= area.getMinY() + 1) {
            maximize();
            return;
        }
        if (stage.getY() < area.getMinY()) stage.setY(area.getMinY());
    }

    private Screen currentScreen() {
        return screenAt(stage.getX() + stage.getWidth() / 2, stage.getY() + stage.getHeight() / 2);
    }

    private static Screen screenAt(double x, double y) {
        List<Screen> screens = Screen.getScreensForRectangle(x, y, 1, 1);
        return screens.isEmpty() ? Screen.getPrimary() : screens.get(0);
    }
}
