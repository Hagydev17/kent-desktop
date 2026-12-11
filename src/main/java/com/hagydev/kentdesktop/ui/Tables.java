package com.hagydev.kentdesktop.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Region;

import java.util.function.Function;

/*
 * Ayudas para enlazar columnas declaradas en FXML con los records del modelo.
 * (PropertyValueFactory no funciona con records porque busca getXxx()).
 */
public final class Tables {

    private Tables() {}

    /*
     * Ajuste de columnas según el espacio disponible:
     *  - si caben con su ancho preferido, se estiran para llenar la tabla;
     *  - si no caben (ventana chica o panel de formulario abierto), conservan su
     *    ancho preferido y aparece scroll horizontal, en lugar de cortar el texto.
     * (Las políticas "constrained" de JavaFX nunca muestran scroll horizontal.)
     */
    public static void autoFit(TableView<?> table) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.widthProperty().addListener((obs, old, width) -> updatePolicy(table));
    }

    private static void updatePolicy(TableView<?> table) {
        double needed = 24; // bordes + barra vertical
        for (TableColumn<?, ?> column : table.getColumns()) needed += column.getPrefWidth();
        boolean fits = table.getWidth() >= needed;

        var policy = fits
                ? TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
                : TableView.UNCONSTRAINED_RESIZE_POLICY;
        if (table.getColumnResizePolicy() == policy) return;
        table.setColumnResizePolicy(policy);

        if (!fits) {
            /* La política anterior cambió los anchos; se restauran a su valor preferido */
            for (TableColumn<?, ?> column : table.getColumns()) {
                double pref = column.getPrefWidth();
                column.setPrefWidth(pref + 1);
                column.setPrefWidth(pref);
            }
        }
    }

    /* Valor crudo: se usa también para ordenar la columna */
    public static <S, V> void bind(TableColumn<S, V> column, Function<S, V> getter) {
        column.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(getter.apply(data.getValue())));
    }

    /* Valor crudo para ordenar + texto formateado para mostrar */
    public static <S, V> void bind(TableColumn<S, V> column, Function<S, V> getter, Function<V, String> formatter) {
        bind(column, getter);
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) setText(null);
                else setText(item == null ? "—" : formatter.apply(item));
            }
        });
    }

    /* Columna que pinta el valor como "pastilla" de color (estados, roles) */
    public static <S, V> void badge(TableColumn<S, V> column, Function<S, V> getter,
                                    Function<V, String> text, Function<V, String> styleClass) {
        bind(column, getter);
        column.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();

            {
                /* El badge nunca se recorta con "..." */
                badge.setMinWidth(Region.USE_PREF_SIZE);
            }

            @Override
            protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty) {
                    setGraphic(null);
                    return;
                }
                badge.setText(text.apply(item));
                badge.getStyleClass().setAll("badge", styleClass.apply(item));
                setGraphic(badge);
            }
        });
    }
}
