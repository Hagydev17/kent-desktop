package com.hagydev.kentdesktop.modules;

import com.hagydev.kentdesktop.model.AmountRequest;
import com.hagydev.kentdesktop.model.Client;
import com.hagydev.kentdesktop.model.Credit;
import com.hagydev.kentdesktop.model.CreditMath;
import com.hagydev.kentdesktop.model.CreditRequest;
import com.hagydev.kentdesktop.model.CreditStatus;
import com.hagydev.kentdesktop.model.Frequency;
import com.hagydev.kentdesktop.model.Payment;
import com.hagydev.kentdesktop.ui.CrudController;
import com.hagydev.kentdesktop.ui.Dialogs;
import com.hagydev.kentdesktop.ui.Formats;
import com.hagydev.kentdesktop.ui.IdOption;
import com.hagydev.kentdesktop.ui.Tables;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/*
 * Módulo de créditos. El backend no permite eliminar créditos: en su lugar se
 * "cierran" (PATCH /credit/{id}/close). Al editar solo se puede cambiar el monto.
 */
public class CreditsController extends CrudController<Credit> {

    private static final String ALL = "Todos los estados";

    @FXML private TableColumn<Credit, Long> idColumn;
    @FXML private TableColumn<Credit, String> clientColumn;
    @FXML private TableColumn<Credit, BigDecimal> amountColumn;
    @FXML private TableColumn<Credit, BigDecimal> totalColumn;
    @FXML private TableColumn<Credit, BigDecimal> installmentColumn;
    @FXML private TableColumn<Credit, Frequency> frequencyColumn;
    @FXML private TableColumn<Credit, LocalDate> endColumn;
    @FXML private TableColumn<Credit, Double> progressColumn;
    @FXML private TableColumn<Credit, BigDecimal> balanceColumn;
    @FXML private TableColumn<Credit, CreditStatus> statusColumn;

    @FXML private ComboBox<String> statusFilter;
    @FXML private Button closeButton;

    @FXML private ComboBox<IdOption> clientCombo;
    @FXML private TextField amountField;
    @FXML private ComboBox<Frequency> frequencyCombo;
    @FXML private DatePicker startDatePicker;
    @FXML private Label editHint;
    @FXML private Label clientHint;
    @FXML private Label totalPreview;
    @FXML private Label installmentPreview;
    @FXML private Label installmentHint;
    @FXML private Label endPreview;

    private Map<Long, Client> clients = Map.of();
    private Map<Long, BigDecimal> paidByCredit = Map.of();
    private boolean clientsAvailable;

    @Override
    protected void setupColumns() {
        Tables.bind(idColumn, Credit::id);
        Tables.bind(clientColumn, this::clientName);
        Tables.bind(amountColumn, Credit::amount, Formats::money);
        Tables.bind(totalColumn, Credit::totalAmount, Formats::money);
        Tables.bind(installmentColumn, Credit::payment, Formats::money);
        Tables.bind(frequencyColumn, Credit::frequency, Frequency::label);
        Tables.bind(endColumn, Credit::endDate, Formats::date);
        Tables.bind(balanceColumn, this::balance, Formats::money);
        Tables.badge(statusColumn, this::displayStatus, CreditStatus::label, CreditStatus::styleClass);

        /* Avance de pago: barra + porcentaje */
        Tables.bind(progressColumn, this::progress);
        progressColumn.setCellFactory(col -> new TableCell<>() {
            private final ProgressBar bar = new ProgressBar();
            private final Label percent = new Label();
            private final HBox box = new HBox(8, bar, percent);

            {
                bar.getStyleClass().add("credit-progress");
                bar.setPrefWidth(50);
                percent.setMinWidth(Region.USE_PREF_SIZE);
                percent.getStyleClass().add("muted");
                box.setAlignment(Pos.CENTER_LEFT);
            }

            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                setText(null);
                if (empty || value == null) {
                    setGraphic(null);
                    return;
                }
                bar.setProgress(value);
                percent.setText(Math.round(value * 100) + "%");
                setGraphic(box);
            }
        });

        statusFilter.getItems().setAll(ALL, CreditStatus.ACTIVE.label(),
                CreditStatus.OVERDUE.label(), CreditStatus.COMPLETED.label());
        statusFilter.setValue(ALL);
        statusFilter.valueProperty().addListener((obs, old, value) -> applyFilter());
    }

    @Override
    protected void setupForm() {
        IdOption.install(clientCombo);
        Formats.configure(startDatePicker);
        frequencyCombo.getItems().setAll(Frequency.values());
        editHint.managedProperty().bind(editHint.visibleProperty());
        clientHint.managedProperty().bind(clientHint.visibleProperty());

        amountField.textProperty().addListener((obs, old, value) -> updatePreview());
        frequencyCombo.valueProperty().addListener((obs, old, value) -> updatePreview());
        startDatePicker.valueProperty().addListener((obs, old, value) -> updatePreview());
    }

    @Override
    protected List<Credit> fetchAll() throws Exception {
        return api.getList("/credit", Credit.class);
    }

    @Override
    protected Runnable fetchLookups() {
        Map<Long, Client> clientMap = null;
        Map<Long, BigDecimal> paid = new HashMap<>();
        try {
            clientMap = api.getList("/client", Client.class).stream()
                    .collect(Collectors.toMap(Client::id, c -> c, (a, b) -> a));
        } catch (Exception ignored) {
            /* Se mostrará el id del cliente */
        }
        try {
            for (Payment p : api.getList("/payment", Payment.class)) {
                if (p.amount() != null) paid.merge(p.creditId(), p.amount(), BigDecimal::add);
            }
        } catch (Exception ignored) {
            /* Sin pagos: el avance aparecerá en 0% */
        }
        Map<Long, Client> finalClients = clientMap;
        return () -> {
            clientsAvailable = finalClients != null;
            clients = finalClients == null ? Map.of() : finalClients;
            paidByCredit = paid;
        };
    }

    /* ===================== Valores derivados ===================== */

    private String clientName(Credit c) {
        Client client = clients.get(c.clientId());
        return client == null ? "Cliente #" + c.clientId() : client.fullName();
    }

    private BigDecimal paid(Credit c) {
        return paidByCredit.getOrDefault(c.id(), BigDecimal.ZERO);
    }

    private BigDecimal balance(Credit c) {
        if (c.totalAmount() == null) return null;
        BigDecimal balance = c.totalAmount().subtract(paid(c));
        return balance.signum() < 0 ? BigDecimal.ZERO : balance;
    }

    private Double progress(Credit c) {
        if (c.totalAmount() == null || c.totalAmount().signum() == 0) return 0d;
        double ratio = paid(c).divide(c.totalAmount(), 4, RoundingMode.HALF_UP).doubleValue();
        return Math.min(1d, ratio);
    }

    /*
     * El backend no marca automáticamente los créditos vencidos; aquí se considera
     * vencido un crédito activo cuya fecha final ya pasó y que aún tiene saldo.
     */
    private CreditStatus displayStatus(Credit c) {
        if (c.isActive() && c.endDate() != null && c.endDate().isBefore(LocalDate.now())) {
            BigDecimal balance = balance(c);
            if (balance != null && balance.signum() > 0) return CreditStatus.OVERDUE;
        }
        return c.status();
    }

    /* ===================== Filtros y acciones ===================== */

    @Override
    protected boolean matches(Credit c, String query) {
        return contains(clientName(c), query) || contains(c.id(), query) || contains("#" + c.id(), query);
    }

    @Override
    protected boolean extraFilter(Credit c) {
        String status = statusFilter.getValue();
        return status == null || ALL.equals(status) || displayStatus(c).label().equals(status);
    }

    @Override
    protected String summary(List<Credit> visible, int total) {
        BigDecimal pending = visible.stream()
                .filter(Credit::isActive)
                .map(this::balance)
                .filter(b -> b != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return visible.size() + " de " + total + " créditos · por cobrar " + Formats.money(pending);
    }

    @Override
    protected boolean canEdit(Credit c) {
        return c.isActive();
    }

    @Override
    protected void updateActions(Credit selected) {
        super.updateActions(selected);
        closeButton.setDisable(selected == null || !selected.isActive());
    }

    @FXML
    private void handleClose() {
        Credit credit = selected();
        if (credit == null || !credit.isActive()) return;

        BigDecimal balance = balance(credit);
        String detail = balance != null && balance.signum() > 0
                ? "Aún tiene un saldo pendiente de " + Formats.money(balance) + ". "
                : "";
        boolean confirmed = Dialogs.confirm(window(),
                "¿Cerrar el crédito #" + credit.id() + " de " + clientName(credit) + "?",
                detail + "El crédito se marcará como completado y ya no aceptará pagos.",
                "Cerrar crédito");
        if (!confirmed) return;

        Long id = credit.id();
        runAction(() -> api.patch("/credit/" + id + "/close", Credit.class), "Crédito #" + id + " cerrado");
    }

    /* ===================== Formulario ===================== */

    @Override
    protected String formTitleFor(Credit item) {
        return item == null ? "Nuevo crédito" : "Editar crédito #" + item.id();
    }

    @Override
    protected void fillForm(Credit c) {
        boolean creating = c == null;

        /* Al crear solo se ofrecen clientes sin un crédito activo */
        Set<Long> withActiveCredit = items.stream()
                .filter(Credit::isActive)
                .map(Credit::clientId)
                .collect(Collectors.toSet());
        List<IdOption> options = clientsAvailable
                ? clients.values().stream()
                    .filter(client -> !creating || !withActiveCredit.contains(client.id()))
                    .sorted(Comparator.comparing(Client::fullName, String.CASE_INSENSITIVE_ORDER))
                    .map(client -> new IdOption(client.id(), client.fullName() + "  ·  " + client.phone()))
                    .toList()
                : null;
        IdOption.populate(clientCombo, options, "ID del cliente");

        if (creating) {
            IdOption.select(clientCombo, null);
            amountField.clear();
            frequencyCombo.setValue(Frequency.DAILY);
            startDatePicker.setValue(LocalDate.now());
        } else {
            IdOption.select(clientCombo, c.clientId());
            amountField.setText(Formats.plainAmount(c.amount()));
            frequencyCombo.setValue(c.frequency());
            startDatePicker.setValue(c.startDate());
        }

        /* El backend solo permite modificar el monto */
        clientCombo.setDisable(!creating);
        frequencyCombo.setDisable(!creating);
        startDatePicker.setDisable(!creating);
        editHint.setVisible(!creating);
        clientHint.setVisible(creating && clientsAvailable);
        updatePreview();

        if (creating) clientCombo.requestFocus();
        else amountField.requestFocus();
    }

    private void updatePreview() {
        BigDecimal amount = Formats.parseAmount(amountField.getText());
        Frequency frequency = frequencyCombo.getValue();
        LocalDate start = startDatePicker.getValue();

        if (amount == null || frequency == null) {
            totalPreview.setText("—");
            installmentPreview.setText("—");
        } else {
            BigDecimal total = CreditMath.total(amount);
            totalPreview.setText(Formats.money(total));
            installmentPreview.setText(Formats.money(CreditMath.installment(total, frequency)));
        }
        installmentHint.setText(frequency == Frequency.WEEKLY
                ? "4 pagos semanales"
                : "20 pagos diarios (lunes a sábado)");
        endPreview.setText(start == null || frequency == null ? "—" : Formats.date(CreditMath.endDate(start, frequency)));
    }

    @Override
    protected String validateForm() {
        if (editing == null && IdOption.selectedId(clientCombo) == null) return "Selecciona un cliente.";
        if (Formats.parseAmount(amountField.getText()) == null)
            return "Captura un monto válido mayor a cero (máximo 2 decimales).";
        if (frequencyCombo.getValue() == null) return "Selecciona la frecuencia de pago.";
        if (startDatePicker.getValue() == null) return "Selecciona la fecha de inicio (dd/mm/aaaa).";
        return null;
    }

    @Override
    protected Callable<?> buildSave(Credit current) {
        BigDecimal amount = Formats.parseAmount(amountField.getText());
        if (current != null) {
            Long id = current.id();
            return () -> api.patch("/credit/" + id, new AmountRequest(amount), Credit.class);
        }
        CreditRequest request = new CreditRequest(
                IdOption.selectedId(clientCombo), amount, frequencyCombo.getValue(), startDatePicker.getValue());
        return () -> api.post("/credit", request, Credit.class);
    }

    @Override
    protected String savedMessage(boolean created) {
        return created ? "Crédito otorgado correctamente" : "Crédito actualizado correctamente";
    }
}
