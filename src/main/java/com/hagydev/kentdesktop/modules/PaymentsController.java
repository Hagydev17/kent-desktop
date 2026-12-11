package com.hagydev.kentdesktop.modules;

import com.hagydev.kentdesktop.http.SessionManager;
import com.hagydev.kentdesktop.model.AmountRequest;
import com.hagydev.kentdesktop.model.Client;
import com.hagydev.kentdesktop.model.Credit;
import com.hagydev.kentdesktop.model.Payment;
import com.hagydev.kentdesktop.model.PaymentRequest;
import com.hagydev.kentdesktop.model.User;
import com.hagydev.kentdesktop.model.UserRole;
import com.hagydev.kentdesktop.ui.CrudController;
import com.hagydev.kentdesktop.ui.Formats;
import com.hagydev.kentdesktop.ui.IdOption;
import com.hagydev.kentdesktop.ui.Tables;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/*
 * Módulo de pagos. Para registrar un pago el backend exige el id del crédito y del
 * cobrador. Las listas de créditos (/credit) y usuarios (/user) dependen del rol:
 * si no se pueden consultar, los combos pasan a captura manual de id.
 */
public class PaymentsController extends CrudController<Payment> {

    @FXML private TableColumn<Payment, Long> idColumn;
    @FXML private TableColumn<Payment, LocalDate> dateColumn;
    @FXML private TableColumn<Payment, Long> creditColumn;
    @FXML private TableColumn<Payment, String> clientColumn;
    @FXML private TableColumn<Payment, String> collectorColumn;
    @FXML private TableColumn<Payment, BigDecimal> amountColumn;
    @FXML private TableColumn<Payment, LocalDateTime> createdColumn;

    @FXML private ComboBox<IdOption> creditCombo;
    @FXML private ComboBox<IdOption> collectorCombo;
    @FXML private TextField amountField;
    @FXML private Label creditInfo;
    @FXML private Label editHint;

    /* Catálogos; null = no se pudieron consultar (sin permiso) */
    private Map<Long, Credit> credits;
    private Map<Long, Client> clients;
    private Map<Long, User> users;
    private Map<Long, BigDecimal> paidByCredit = Map.of();

    /* Último monto precargado automáticamente, para no pisar lo que el usuario escribió */
    private String autoAmount = "";

    @Override
    protected void setupColumns() {
        Tables.bind(idColumn, Payment::id);
        Tables.bind(dateColumn, Payment::paymentDate, Formats::date);
        Tables.bind(creditColumn, Payment::creditId, id -> "#" + id);
        Tables.bind(clientColumn, this::clientName);
        Tables.bind(collectorColumn, p -> userName(p.collectorId()));
        Tables.bind(amountColumn, Payment::amount, Formats::money);
        Tables.bind(createdColumn, Payment::createdAt, Formats::dateTime);
        /* Los más recientes primero */
        dateColumn.setSortType(TableColumn.SortType.DESCENDING);
        table.getSortOrder().setAll(List.of(dateColumn));
    }

    @Override
    protected void setupForm() {
        IdOption.install(creditCombo);
        IdOption.install(collectorCombo);
        creditInfo.managedProperty().bind(creditInfo.visibleProperty());
        editHint.managedProperty().bind(editHint.visibleProperty());
        creditCombo.valueProperty().addListener((obs, old, value) -> onCreditSelected());
    }

    @Override
    protected List<Payment> fetchAll() throws Exception {
        return api.getList("/payment", Payment.class);
    }

    @Override
    protected Runnable fetchLookups() {
        Map<Long, Credit> creditMap = tryMap("/credit", Credit.class, Credit::id);
        Map<Long, Client> clientMap = tryMap("/client", Client.class, Client::id);
        Map<Long, User> userMap = tryMap("/user", User.class, User::id);
        return () -> {
            credits = creditMap;
            clients = clientMap;
            users = userMap;
        };
    }

    private <V> Map<Long, V> tryMap(String path, Class<V> type, java.util.function.Function<V, Long> id) {
        try {
            return api.getList(path, type).stream().collect(Collectors.toMap(id, v -> v, (a, b) -> a));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    protected void onDataLoaded() {
        /* Total pagado por crédito, para mostrar el saldo en el formulario */
        Map<Long, BigDecimal> paid = new HashMap<>();
        for (Payment p : items) {
            if (p.amount() != null) paid.merge(p.creditId(), p.amount(), BigDecimal::add);
        }
        paidByCredit = paid;
    }

    /* ===================== Valores derivados ===================== */

    private String clientName(Payment p) {
        if (credits == null) return "—";
        Credit credit = credits.get(p.creditId());
        if (credit == null) return "—";
        return clientNameById(credit.clientId());
    }

    private String clientNameById(Long clientId) {
        Client client = clients == null ? null : clients.get(clientId);
        return client == null ? "Cliente #" + clientId : client.fullName();
    }

    private String userName(Long userId) {
        User user = users == null ? null : users.get(userId);
        return user == null ? "Usuario #" + userId : user.fullName();
    }

    @Override
    protected boolean matches(Payment p, String query) {
        return contains(clientName(p), query) || contains(userName(p.collectorId()), query)
                || contains("#" + p.creditId(), query) || contains(p.id(), query)
                || contains(Formats.date(p.paymentDate()), query);
    }

    @Override
    protected String summary(List<Payment> visible, int total) {
        BigDecimal sum = visible.stream()
                .map(Payment::amount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return visible.size() + " de " + total + " pagos · total " + Formats.money(sum);
    }

    /* ===================== Formulario ===================== */

    @Override
    protected String formTitleFor(Payment item) {
        return item == null ? "Registrar pago" : "Editar pago #" + item.id();
    }

    @Override
    protected void fillForm(Payment p) {
        boolean creating = p == null;

        /* Créditos: al registrar solo los activos (el backend rechaza pagos a créditos cerrados) */
        List<IdOption> creditOptions = credits == null ? null : credits.values().stream()
                .filter(c -> !creating || c.isActive())
                .sorted(Comparator.comparing(Credit::id))
                .map(c -> new IdOption(c.id(), "#" + c.id() + "  ·  " + clientNameById(c.clientId())
                        + "  ·  cuota " + Formats.money(c.payment())))
                .toList();
        IdOption.populate(creditCombo, creditOptions, "ID del crédito");

        /* Cobradores primero, luego el resto de usuarios activos */
        List<IdOption> collectorOptions = users == null ? null : users.values().stream()
                .filter(u -> !creating || u.active())
                .sorted(Comparator.comparing((User u) -> u.role() != UserRole.COLLECTOR)
                        .thenComparing(User::fullName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new IdOption(u.id(), u.fullName() + "  ·  " + (u.role() == null ? "" : u.role().label())))
                .toList();
        IdOption.populate(collectorCombo, collectorOptions, "ID del cobrador");

        autoAmount = "";
        if (creating) {
            IdOption.select(creditCombo, null);
            IdOption.select(collectorCombo, currentUserId());
            amountField.clear();
        } else {
            IdOption.select(creditCombo, p.creditId());
            IdOption.select(collectorCombo, p.collectorId());
            amountField.setText(Formats.plainAmount(p.amount()));
        }

        /* El backend solo permite modificar el monto de un pago */
        creditCombo.setDisable(!creating);
        collectorCombo.setDisable(!creating);
        editHint.setVisible(!creating);
        onCreditSelected();

        if (creating) creditCombo.requestFocus();
        else amountField.requestFocus();
    }

    /* Si quien registra es un cobrador, se preselecciona a sí mismo */
    private Long currentUserId() {
        if (users == null) return null;
        String userName = SessionManager.getInstance().getUserName();
        return users.values().stream()
                .filter(u -> Objects.equals(u.userName(), userName) && u.role() == UserRole.COLLECTOR)
                .map(User::id)
                .findFirst()
                .orElse(null);
    }

    /* Muestra cuota y saldo del crédito elegido y precarga la cuota como monto */
    private void onCreditSelected() {
        Long creditId = creditCombo.isEditable() ? null : IdOption.selectedId(creditCombo);
        Credit credit = credits == null || creditId == null ? null : credits.get(creditId);
        if (credit == null) {
            creditInfo.setVisible(false);
            return;
        }
        BigDecimal paid = paidByCredit.getOrDefault(credit.id(), BigDecimal.ZERO);
        BigDecimal balance = credit.totalAmount() == null ? null : credit.totalAmount().subtract(paid).max(BigDecimal.ZERO);
        creditInfo.setText("Cuota: " + Formats.money(credit.payment())
                + "   ·   Pagado: " + Formats.money(paid)
                + "\nSaldo pendiente: " + Formats.money(balance));
        creditInfo.setVisible(true);

        if (editing == null && (amountField.getText().isBlank() || amountField.getText().equals(autoAmount))) {
            autoAmount = Formats.plainAmount(credit.payment());
            amountField.setText(autoAmount);
        }
    }

    @Override
    protected String validateForm() {
        if (editing == null) {
            if (IdOption.selectedId(creditCombo) == null) return "Selecciona el crédito (o escribe su ID).";
            if (IdOption.selectedId(collectorCombo) == null) return "Selecciona el cobrador (o escribe su ID).";
        }
        if (Formats.parseAmount(amountField.getText()) == null)
            return "Captura un monto válido mayor a cero (máximo 2 decimales).";
        return null;
    }

    @Override
    protected Callable<?> buildSave(Payment current) {
        BigDecimal amount = Formats.parseAmount(amountField.getText());
        if (current != null) {
            Long id = current.id();
            return () -> api.patch("/payment/" + id, new AmountRequest(amount), Payment.class);
        }
        PaymentRequest request = new PaymentRequest(
                IdOption.selectedId(creditCombo), IdOption.selectedId(collectorCombo), amount);
        return () -> api.post("/payment", request, Payment.class);
    }

    @Override
    protected String savedMessage(boolean created) {
        return created ? "Pago registrado correctamente" : "Pago actualizado correctamente";
    }

    @Override
    protected Callable<?> buildDelete(Payment p) {
        Long id = p.id();
        return () -> {
            api.delete("/payment/" + id);
            return null;
        };
    }

    @Override
    protected String describe(Payment p) {
        return "el pago #" + p.id() + " por " + Formats.money(p.amount());
    }
}
