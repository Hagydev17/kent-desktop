package com.hagydev.kentdesktop.modules;

import com.hagydev.kentdesktop.model.Client;
import com.hagydev.kentdesktop.model.ClientRequest;
import com.hagydev.kentdesktop.model.Credit;
import com.hagydev.kentdesktop.model.CreditStatus;
import com.hagydev.kentdesktop.ui.CrudController;
import com.hagydev.kentdesktop.ui.Tables;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/* Módulo de clientes: alta, edición y baja. Muestra el estado de su crédito más relevante. */
public class ClientsController extends CrudController<Client> {

    @FXML private TableColumn<Client, Long> idColumn;
    @FXML private TableColumn<Client, String> nameColumn;
    @FXML private TableColumn<Client, String> phoneColumn;
    @FXML private TableColumn<Client, String> addressColumn;
    @FXML private TableColumn<Client, CreditStatus> creditColumn;

    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField phoneField;
    @FXML private TextArea addressField;

    /* clientId → estado de crédito a mostrar (activo/vencido tiene prioridad sobre completado) */
    private Map<Long, CreditStatus> creditByClient = Map.of();

    @Override
    protected void setupColumns() {
        Tables.bind(idColumn, Client::id);
        Tables.bind(nameColumn, Client::fullName);
        Tables.bind(phoneColumn, Client::phone);
        Tables.bind(addressColumn, Client::address);
        Tables.badge(creditColumn, c -> creditByClient.get(c.id()),
                status -> status == null ? "Sin crédito" : status.label(),
                status -> status == null ? "badge-neutral" : status.styleClass());
    }

    @Override
    protected List<Client> fetchAll() throws Exception {
        return api.getList("/client", Client.class);
    }

    @Override
    protected Runnable fetchLookups() {
        Map<Long, CreditStatus> map = new HashMap<>();
        try {
            for (Credit credit : api.getList("/credit", Credit.class)) {
                map.merge(credit.clientId(), credit.status(), ClientsController::moreRelevant);
            }
        } catch (Exception ignored) {
            /* Sin acceso a créditos: la columna mostrará "Sin crédito" */
        }
        return () -> creditByClient = map;
    }

    private static CreditStatus moreRelevant(CreditStatus a, CreditStatus b) {
        if (a == CreditStatus.OVERDUE || b == CreditStatus.OVERDUE) return CreditStatus.OVERDUE;
        if (a == CreditStatus.ACTIVE || b == CreditStatus.ACTIVE) return CreditStatus.ACTIVE;
        return a;
    }

    @Override
    protected boolean matches(Client c, String query) {
        return contains(c.fullName(), query) || contains(c.phone(), query)
                || contains(c.address(), query) || contains(c.id(), query);
    }

    @Override
    protected String summary(List<Client> visible, int total) {
        return visible.size() == total ? total + " clientes" : visible.size() + " de " + total + " clientes";
    }

    @Override
    protected String formTitleFor(Client item) {
        return item == null ? "Nuevo cliente" : "Editar cliente #" + item.id();
    }

    @Override
    protected void fillForm(Client c) {
        firstNameField.setText(c == null ? "" : c.firstName());
        lastNameField.setText(c == null ? "" : c.lastName());
        phoneField.setText(c == null ? "" : c.phone());
        addressField.setText(c == null ? "" : c.address());
        firstNameField.requestFocus();
    }

    @Override
    protected String validateForm() {
        if (isBlank(firstNameField)) return "El nombre es obligatorio.";
        if (isBlank(lastNameField)) return "Los apellidos son obligatorios.";
        if (isBlank(phoneField)) return "El teléfono es obligatorio.";
        if (!text(phoneField).matches("[0-9+()\\-\\s]{7,20}"))
            return "El teléfono solo puede contener dígitos, espacios, +, - y paréntesis (7 a 20 caracteres).";
        if (addressField.getText() == null || addressField.getText().isBlank())
            return "La dirección es obligatoria.";
        return null;
    }

    @Override
    protected Callable<?> buildSave(Client current) {
        ClientRequest request = new ClientRequest(
                text(firstNameField), text(lastNameField), text(phoneField), addressField.getText().trim());
        if (current == null) return () -> api.post("/client", request, Client.class);
        Long id = current.id();
        return () -> api.patch("/client/" + id, request, Client.class);
    }

    @Override
    protected String savedMessage(boolean created) {
        return created ? "Cliente registrado correctamente" : "Cliente actualizado correctamente";
    }

    @Override
    protected Callable<?> buildDelete(Client c) {
        Long id = c.id();
        return () -> {
            api.delete("/client/" + id);
            return null;
        };
    }

    @Override
    protected String describe(Client c) {
        return "al cliente " + c.fullName();
    }
}
