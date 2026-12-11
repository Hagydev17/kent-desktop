package com.hagydev.kentdesktop.ui;

import com.hagydev.kentdesktop.http.ApiClient;
import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.Callable;

/*
 * Controlador base de los módulos CRUD. Cada vista FXML define:
 *  - un encabezado con buscador (searchField), contador (countLabel) y aviso (noticeLabel)
 *  - la tabla (table)
 *  - un panel lateral de formulario (formPanel) que se muestra al crear o editar
 *
 * Las subclases solo implementan lo específico: columnas, carga de datos,
 * llenado/validación del formulario y la petición de guardado.
 * Toda llamada HTTP se hace en segundo plano con Async.
 */
public abstract class CrudController<T> {

    /* Nodos comunes, inyectados desde el FXML de cada módulo */
    @FXML protected TableView<T> table;
    @FXML protected TextField searchField;
    @FXML protected Label countLabel;
    @FXML protected Label noticeLabel;
    @FXML protected VBox formPanel;
    @FXML protected Label formTitle;
    @FXML protected Label formError;
    @FXML protected Button saveButton;
    /* Opcionales: no todos los módulos permiten editar/eliminar */
    @FXML protected Button editButton;
    @FXML protected Button deleteButton;

    protected final ApiClient api = ApiClient.getInstance();
    protected final ObservableList<T> items = FXCollections.observableArrayList();

    private final FilteredList<T> filtered = new FilteredList<>(items);
    private final Label placeholder = new Label();
    private final PauseTransition noticeTimer = new PauseTransition(Duration.seconds(5));

    /* Registro en edición; null cuando el formulario está creando uno nuevo */
    protected T editing;

    @FXML
    public void initialize() {
        SortedList<T> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        Tables.autoFit(table);
        placeholder.getStyleClass().add("table-placeholder");
        placeholder.setWrapText(true);
        table.setPlaceholder(placeholder);

        /* Doble clic en una fila = editar */
        table.setRowFactory(tv -> {
            TableRow<T> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty() && canEdit(row.getItem())) {
                    openForm(row.getItem());
                }
            });
            return row;
        });

        table.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> updateActions(selected));

        if (searchField != null) {
            searchField.textProperty().addListener((obs, old, text) -> applyFilter());
        }

        /* Los mensajes ocultos no ocupan espacio */
        noticeLabel.managedProperty().bind(noticeLabel.visibleProperty());
        formError.managedProperty().bind(formError.visibleProperty());
        formPanel.managedProperty().bind(formPanel.visibleProperty());
        /* Enter guarda solo cuando el formulario está abierto */
        saveButton.defaultButtonProperty().bind(formPanel.visibleProperty());
        noticeTimer.setOnFinished(e -> noticeLabel.setVisible(false));

        setupColumns();
        setupForm();
        updateActions(null);
        closeForm();
        refresh();
    }

    /* ===================== Puntos de extensión ===================== */

    /* Enlaza las columnas de la tabla (se llama una vez) */
    protected abstract void setupColumns();

    /* Configuración extra del formulario: combos, listeners... */
    protected void setupForm() {}

    /* Hilo de fondo: descarga los registros del módulo */
    protected abstract List<T> fetchAll() throws Exception;

    /*
     * Hilo de fondo: descarga catálogos auxiliares (nombres de clientes, cobradores...).
     * Devuelve lo que hay que aplicar en el hilo de UI. Los errores deben atraparse
     * aquí para que un catálogo sin permiso no impida mostrar la tabla.
     */
    protected Runnable fetchLookups() {
        return () -> {};
    }

    /* ¿El registro coincide con el texto buscado? query ya viene en minúsculas */
    protected abstract boolean matches(T item, String query);

    /* Filtro adicional (por ejemplo, combo de estado) */
    protected boolean extraFilter(T item) {
        return true;
    }

    /* Texto del contador bajo el buscador */
    protected String summary(List<T> visible, int total) {
        return visible.size() == total
                ? total + " registro" + (total == 1 ? "" : "s")
                : visible.size() + " de " + total + " registros";
    }

    /* Título del panel: "Nuevo cliente" / "Editar cliente" */
    protected abstract String formTitleFor(T item);

    /* Llena el formulario con el registro, o lo limpia si es null */
    protected abstract void fillForm(T item);

    /* Devuelve el mensaje de error, o null si el formulario es válido */
    protected abstract String validateForm();

    /*
     * Se llama en el hilo de UI: lee los campos y devuelve la petición a ejecutar
     * en segundo plano. current es null al crear.
     */
    protected abstract Callable<?> buildSave(T current);

    protected abstract String savedMessage(boolean created);

    /* Petición de borrado; null si el módulo no permite eliminar */
    protected Callable<?> buildDelete(T item) {
        return null;
    }

    /* Texto para la confirmación de borrado */
    protected String describe(T item) {
        return "este registro";
    }

    protected boolean canEdit(T item) {
        return true;
    }

    protected boolean canDelete(T item) {
        return true;
    }

    /* Habilita/deshabilita los botones de la barra según la selección */
    protected void updateActions(T selected) {
        if (editButton != null) editButton.setDisable(selected == null || !canEdit(selected));
        if (deleteButton != null) deleteButton.setDisable(selected == null || !canDelete(selected));
    }

    /* ===================== Acciones del FXML ===================== */

    @FXML
    protected void handleRefresh() {
        refresh();
    }

    @FXML
    protected void handleNew() {
        table.getSelectionModel().clearSelection();
        openForm(null);
    }

    @FXML
    protected void handleEdit() {
        T selected = selected();
        if (selected != null && canEdit(selected)) openForm(selected);
    }

    @FXML
    protected void handleDelete() {
        T selected = selected();
        if (selected == null || !canDelete(selected)) return;
        Callable<?> action = buildDelete(selected);
        if (action == null) return;

        boolean confirmed = Dialogs.confirm(window(), "¿Eliminar " + describe(selected) + "?",
                "Esta acción no se puede deshacer.", "Eliminar");
        if (confirmed) runAction(action, "Registro eliminado correctamente");
    }

    @FXML
    protected void handleCancel() {
        closeForm();
    }

    @FXML
    protected void handleSave() {
        String error = validateForm();
        if (error != null) {
            showFormError(error);
            return;
        }
        hideFormError();

        boolean creating = editing == null;
        Callable<?> request = buildSave(editing);
        setSaving(true);
        Async.run(request, result -> {
            setSaving(false);
            closeForm();
            showNotice(savedMessage(creating), false);
            refresh();
        }, e -> {
            setSaving(false);
            if (!Errors.handleSession(e)) showFormError(Errors.describe(e));
        });
    }

    /* ===================== Utilidades para subclases ===================== */

    /* Recarga catálogos y registros */
    protected void refresh() {
        placeholder.setText("Cargando...");
        Async.run(() -> {
            Runnable lookups = fetchLookups();
            List<T> data = fetchAll();
            return new Loaded<>(lookups, data);
        }, loaded -> {
            loaded.lookups().run();
            items.setAll(loaded.data());
            placeholder.setText("No hay registros para mostrar.");
            applyFilter();
            onDataLoaded();
        }, e -> {
            if (Errors.handleSession(e)) return;
            items.clear();
            placeholder.setText(Errors.describe(e));
            applyFilter();
        });
    }

    /* Se llama después de cada recarga exitosa */
    protected void onDataLoaded() {}

    /* Ejecuta una acción puntual (eliminar, cerrar crédito...) y recarga */
    protected void runAction(Callable<?> action, String successMessage) {
        table.setDisable(true);
        Async.run(action, result -> {
            table.setDisable(false);
            showNotice(successMessage, false);
            refresh();
        }, e -> {
            table.setDisable(false);
            if (!Errors.handleSession(e)) showNotice(Errors.describe(e), true);
        });
    }

    protected void applyFilter() {
        String query = searchField == null ? "" : searchField.getText().trim().toLowerCase();
        filtered.setPredicate(item -> extraFilter(item) && (query.isEmpty() || matches(item, query)));
        if (countLabel != null) countLabel.setText(summary(filtered, items.size()));
    }

    protected void openForm(T item) {
        editing = item;
        formTitle.setText(formTitleFor(item));
        hideFormError();
        fillForm(item);
        formPanel.setVisible(true);
    }

    protected void closeForm() {
        editing = null;
        formPanel.setVisible(false);
        hideFormError();
    }

    protected void showNotice(String message, boolean error) {
        noticeLabel.setText(message);
        noticeLabel.getStyleClass().setAll("label", "notice", error ? "notice-error" : "notice-success");
        noticeLabel.setVisible(true);
        noticeTimer.playFromStart();
    }

    protected void showFormError(String message) {
        formError.setText(message);
        formError.setVisible(true);
    }

    protected void hideFormError() {
        formError.setVisible(false);
    }

    protected T selected() {
        return table.getSelectionModel().getSelectedItem();
    }

    protected Window window() {
        return table.getScene() == null ? null : table.getScene().getWindow();
    }

    /* Helpers de validación */
    protected static boolean isBlank(TextField field) {
        return field.getText() == null || field.getText().isBlank();
    }

    protected static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    protected static boolean contains(Object value, String query) {
        return value != null && value.toString().toLowerCase().contains(query);
    }

    private void setSaving(boolean saving) {
        saveButton.setDisable(saving);
        saveButton.setText(saving ? "Guardando..." : "Guardar");
    }

    private record Loaded<E>(Runnable lookups, List<E> data) {}
}
