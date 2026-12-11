package com.hagydev.kentdesktop.modules;

import com.hagydev.kentdesktop.model.Route;
import com.hagydev.kentdesktop.model.RouteRequest;
import com.hagydev.kentdesktop.model.User;
import com.hagydev.kentdesktop.model.UserRole;
import com.hagydev.kentdesktop.ui.CrudController;
import com.hagydev.kentdesktop.ui.Formats;
import com.hagydev.kentdesktop.ui.IdOption;
import com.hagydev.kentdesktop.ui.Tables;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/*
 * Módulo de rutas de cobranza. El backend no tiene DELETE para rutas, y el
 * POST solo recibe el nombre: si se elige cobrador al crear, se asigna con
 * un PATCH inmediatamente después.
 */
public class RoutesController extends CrudController<Route> {

    @FXML private TableColumn<Route, Long> idColumn;
    @FXML private TableColumn<Route, String> nameColumn;
    @FXML private TableColumn<Route, String> collectorColumn;
    @FXML private TableColumn<Route, Boolean> statusColumn;
    @FXML private TableColumn<Route, LocalDateTime> createdColumn;

    @FXML private TextField nameField;
    @FXML private ComboBox<IdOption> collectorCombo;

    /* null = sin permiso para consultar /user */
    private Map<Long, User> users;

    @Override
    protected void setupColumns() {
        Tables.bind(idColumn, Route::id);
        Tables.bind(nameColumn, Route::name);
        Tables.bind(collectorColumn, this::collectorName);
        Tables.badge(statusColumn, Route::active,
                active -> active ? "Activa" : "Inactiva",
                active -> active ? "badge-success" : "badge-neutral");
        Tables.bind(createdColumn, Route::createdAt, Formats::dateTime);
    }

    @Override
    protected void setupForm() {
        IdOption.install(collectorCombo);
    }

    @Override
    protected List<Route> fetchAll() throws Exception {
        return api.getList("/route", Route.class);
    }

    @Override
    protected Runnable fetchLookups() {
        Map<Long, User> map;
        try {
            map = api.getList("/user", User.class).stream()
                    .collect(Collectors.toMap(User::id, u -> u, (a, b) -> a));
        } catch (Exception e) {
            map = null;
        }
        Map<Long, User> result = map;
        return () -> users = result;
    }

    private String collectorName(Route r) {
        if (r.collectorId() == null) return "Sin asignar";
        User user = users == null ? null : users.get(r.collectorId());
        return user == null ? "Usuario #" + r.collectorId() : user.fullName();
    }

    @Override
    protected boolean matches(Route r, String query) {
        return contains(r.name(), query) || contains(collectorName(r), query) || contains(r.id(), query);
    }

    @Override
    protected String summary(List<Route> visible, int total) {
        long unassigned = visible.stream().filter(r -> r.collectorId() == null).count();
        return visible.size() + " de " + total + " rutas · " + unassigned + " sin cobrador";
    }

    @Override
    protected String formTitleFor(Route item) {
        return item == null ? "Nueva ruta" : "Editar ruta #" + item.id();
    }

    @Override
    protected void fillForm(Route r) {
        List<IdOption> options = users == null ? null : users.values().stream()
                .filter(u -> u.role() == UserRole.COLLECTOR && u.active())
                .sorted(Comparator.comparing(User::fullName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new IdOption(u.id(), u.fullName() + "  ·  @" + u.userName()))
                .toList();
        IdOption.populate(collectorCombo, options, "ID del cobrador (opcional)");

        nameField.setText(r == null ? "" : r.name());
        IdOption.select(collectorCombo, r == null ? null : r.collectorId());
        nameField.requestFocus();
    }

    @Override
    protected String validateForm() {
        if (isBlank(nameField)) return "El nombre de la ruta es obligatorio.";
        boolean typedSomething = collectorCombo.isEditable() && !collectorCombo.getEditor().getText().isBlank();
        if (typedSomething && IdOption.selectedId(collectorCombo) == null)
            return "El ID del cobrador debe ser un número.";
        return null;
    }

    @Override
    protected Callable<?> buildSave(Route current) {
        String name = text(nameField);
        Long collectorId = IdOption.selectedId(collectorCombo);
        if (current != null) {
            Long id = current.id();
            return () -> api.patch("/route/" + id, new RouteRequest(name, collectorId), Route.class);
        }
        return () -> {
            Route created = api.post("/route", new RouteRequest(name, null), Route.class);
            if (collectorId != null && created != null) {
                return api.patch("/route/" + created.id(), new RouteRequest(null, collectorId), Route.class);
            }
            return created;
        };
    }

    @Override
    protected String savedMessage(boolean created) {
        return created ? "Ruta creada correctamente" : "Ruta actualizada correctamente";
    }
}
