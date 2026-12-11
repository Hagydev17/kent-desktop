package com.hagydev.kentdesktop.modules;

import com.hagydev.kentdesktop.http.SessionManager;
import com.hagydev.kentdesktop.model.User;
import com.hagydev.kentdesktop.model.UserRequest;
import com.hagydev.kentdesktop.model.UserRole;
import com.hagydev.kentdesktop.ui.CrudController;
import com.hagydev.kentdesktop.ui.Formats;
import com.hagydev.kentdesktop.ui.Tables;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;

/* Módulo de usuarios. En el backend /user/** solo está permitido para SUPER_ADMIN. */
public class UsersController extends CrudController<User> {

    private static final int MIN_PASSWORD = 6;

    @FXML private TableColumn<User, Long> idColumn;
    @FXML private TableColumn<User, String> nameColumn;
    @FXML private TableColumn<User, String> userNameColumn;
    @FXML private TableColumn<User, UserRole> roleColumn;
    @FXML private TableColumn<User, Boolean> statusColumn;
    @FXML private TableColumn<User, LocalDateTime> createdColumn;

    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField userNameField;
    @FXML private PasswordField passwordField;
    @FXML private Label passwordHint;
    @FXML private ComboBox<UserRole> roleCombo;
    @FXML private CheckBox activeCheck;

    @Override
    protected void setupColumns() {
        Tables.bind(idColumn, User::id);
        Tables.bind(nameColumn, User::fullName);
        Tables.bind(userNameColumn, User::userName, name -> "@" + name);
        Tables.badge(roleColumn, User::role,
                role -> role == null ? "—" : role.label(),
                role -> role == null ? "badge-neutral" : role.styleClass());
        Tables.badge(statusColumn, User::active,
                active -> active ? "Activo" : "Inactivo",
                active -> active ? "badge-success" : "badge-neutral");
        Tables.bind(createdColumn, User::createdAt, Formats::dateTime);
    }

    @Override
    protected void setupForm() {
        roleCombo.getItems().setAll(UserRole.values());
        activeCheck.managedProperty().bind(activeCheck.visibleProperty());
    }

    @Override
    protected List<User> fetchAll() throws Exception {
        return api.getList("/user", User.class);
    }

    @Override
    protected boolean matches(User u, String query) {
        return contains(u.fullName(), query) || contains(u.userName(), query)
                || (u.role() != null && contains(u.role().label(), query)) || contains(u.id(), query);
    }

    @Override
    protected String summary(List<User> visible, int total) {
        long collectors = visible.stream().filter(u -> u.role() == UserRole.COLLECTOR).count();
        return visible.size() + " de " + total + " usuarios · " + collectors
                + (collectors == 1 ? " cobrador" : " cobradores");
    }

    /* No se permite que el usuario se elimine a sí mismo */
    @Override
    protected boolean canDelete(User u) {
        return !isCurrentUser(u);
    }

    private boolean isCurrentUser(User u) {
        return Objects.equals(u.userName(), SessionManager.getInstance().getUserName());
    }

    @Override
    protected String formTitleFor(User item) {
        return item == null ? "Nuevo usuario" : "Editar usuario #" + item.id();
    }

    @Override
    protected void fillForm(User u) {
        boolean creating = u == null;
        firstNameField.setText(creating ? "" : u.firstName());
        lastNameField.setText(creating ? "" : u.lastName());
        userNameField.setText(creating ? "" : u.userName());
        passwordField.clear();
        roleCombo.setValue(creating ? UserRole.COLLECTOR : u.role());
        activeCheck.setSelected(creating || u.active());

        passwordHint.setText(creating
                ? "Mínimo " + MIN_PASSWORD + " caracteres."
                : "Déjala vacía para conservar la contraseña actual.");
        /* Al crear, el backend siempre da de alta usuarios activos */
        activeCheck.setVisible(!creating);
        /*
         * Evita que el usuario se quite a sí mismo el rol o se desactive. Tampoco puede
         * cambiar su propio username: el JWT lo usa como subject y la sesión quedaría inválida.
         */
        boolean self = !creating && isCurrentUser(u);
        userNameField.setDisable(self);
        roleCombo.setDisable(self);
        activeCheck.setDisable(self);
        firstNameField.requestFocus();
    }

    @Override
    protected String validateForm() {
        if (isBlank(firstNameField)) return "El nombre es obligatorio.";
        if (isBlank(lastNameField)) return "Los apellidos son obligatorios.";
        if (isBlank(userNameField)) return "El nombre de usuario es obligatorio.";
        if (text(userNameField).contains(" ")) return "El nombre de usuario no puede contener espacios.";
        String password = passwordField.getText();
        if (editing == null && password.length() < MIN_PASSWORD)
            return "La contraseña debe tener al menos " + MIN_PASSWORD + " caracteres.";
        if (editing != null && !password.isEmpty() && password.length() < MIN_PASSWORD)
            return "La nueva contraseña debe tener al menos " + MIN_PASSWORD + " caracteres.";
        if (roleCombo.getValue() == null) return "Selecciona un rol.";
        return null;
    }

    @Override
    protected Callable<?> buildSave(User current) {
        String password = passwordField.getText().isEmpty() ? null : passwordField.getText();
        if (current == null) {
            UserRequest request = new UserRequest(text(firstNameField), text(lastNameField),
                    text(userNameField), password, roleCombo.getValue(), null);
            return () -> api.post("/user", request, User.class);
        }
        UserRequest request = new UserRequest(text(firstNameField), text(lastNameField),
                text(userNameField), password, roleCombo.getValue(), activeCheck.isSelected());
        Long id = current.id();
        return () -> api.patch("/user/" + id, request, User.class);
    }

    @Override
    protected String savedMessage(boolean created) {
        return created ? "Usuario creado correctamente" : "Usuario actualizado correctamente";
    }

    @Override
    protected Callable<?> buildDelete(User u) {
        Long id = u.id();
        return () -> {
            api.delete("/user/" + id);
            return null;
        };
    }

    @Override
    protected String describe(User u) {
        return "al usuario @" + u.userName();
    }
}
