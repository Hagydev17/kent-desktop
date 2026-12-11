package com.hagydev.kentdesktop.modules;

import com.hagydev.kentdesktop.http.ApiClient;
import com.hagydev.kentdesktop.http.SessionManager;
import com.hagydev.kentdesktop.model.Client;
import com.hagydev.kentdesktop.model.Credit;
import com.hagydev.kentdesktop.model.CreditStatus;
import com.hagydev.kentdesktop.model.Payment;
import com.hagydev.kentdesktop.ui.Async;
import com.hagydev.kentdesktop.ui.Errors;
import com.hagydev.kentdesktop.ui.Formats;
import com.hagydev.kentdesktop.ui.Tables;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/*
 * Pantalla de inicio: indicadores generales de la cartera.
 * Cada catálogo se consulta por separado; si el rol no tiene acceso a alguno,
 * el indicador correspondiente muestra "—".
 */
public class DashboardController {

    private static final int DUE_SOON_DAYS = 7;

    @FXML private Label greetingLabel;
    @FXML private Label dateLabel;
    @FXML private Label noticeLabel;

    @FXML private Label clientsValue;
    @FXML private Label activeCreditsValue;
    @FXML private Label activeCreditsHint;
    @FXML private Label portfolioValue;
    @FXML private Label collectedTodayValue;
    @FXML private Label collectedTodayHint;
    @FXML private Label overdueValue;

    @FXML private TableView<Payment> recentTable;
    @FXML private TableColumn<Payment, LocalDate> recentDateColumn;
    @FXML private TableColumn<Payment, String> recentClientColumn;
    @FXML private TableColumn<Payment, BigDecimal> recentAmountColumn;

    @FXML private TableView<Credit> dueTable;
    @FXML private TableColumn<Credit, String> dueClientColumn;
    @FXML private TableColumn<Credit, LocalDate> dueDateColumn;
    @FXML private TableColumn<Credit, BigDecimal> dueBalanceColumn;

    private Map<Long, Client> clients = Map.of();
    private Map<Long, Credit> credits = Map.of();
    private Map<Long, BigDecimal> paidByCredit = Map.of();

    @FXML
    public void initialize() {
        greetingLabel.setText("Hola, " + SessionManager.getInstance().getUserName());
        dateLabel.setText("Resumen al " + Formats.date(LocalDate.now()));
        noticeLabel.managedProperty().bind(noticeLabel.visibleProperty());
        noticeLabel.setVisible(false);

        for (TableView<?> table : List.of(recentTable, dueTable)) {
            Tables.autoFit(table);
            table.setPlaceholder(placeholder("Cargando..."));
        }

        Tables.bind(recentDateColumn, Payment::paymentDate, Formats::date);
        Tables.bind(recentClientColumn, this::clientOfPayment);
        Tables.bind(recentAmountColumn, Payment::amount, Formats::money);

        Tables.bind(dueClientColumn, c -> clientName(c.clientId()));
        Tables.bind(dueDateColumn, Credit::endDate, Formats::date);
        Tables.bind(dueBalanceColumn, this::balance, Formats::money);

        load();
    }

    @FXML
    private void handleRefresh() {
        load();
    }

    private void load() {
        Async.run(Snapshot::fetch, this::apply, e -> {
            if (!Errors.handleSession(e)) showNotice(Errors.describe(e));
        });
    }

    private void apply(Snapshot data) {
        if (data.sessionError() != null && Errors.handleSession(data.sessionError())) return;

        clients = data.clients() == null ? Map.of()
                : data.clients().stream().collect(Collectors.toMap(Client::id, c -> c, (a, b) -> a));
        credits = data.credits() == null ? Map.of()
                : data.credits().stream().collect(Collectors.toMap(Credit::id, c -> c, (a, b) -> a));
        Map<Long, BigDecimal> paid = new HashMap<>();
        if (data.payments() != null) {
            data.payments().forEach(p -> {
                if (p.amount() != null) paid.merge(p.creditId(), p.amount(), BigDecimal::add);
            });
        }
        paidByCredit = paid;

        LocalDate today = LocalDate.now();

        clientsValue.setText(data.clients() == null ? "—" : String.valueOf(data.clients().size()));

        if (data.credits() == null) {
            activeCreditsValue.setText("—");
            portfolioValue.setText("—");
            overdueValue.setText("—");
            activeCreditsHint.setText("sin acceso");
            dueTable.setPlaceholder(placeholder("Sin acceso a créditos"));
        } else {
            List<Credit> active = data.credits().stream().filter(Credit::isActive).toList();
            activeCreditsValue.setText(String.valueOf(active.size()));
            activeCreditsHint.setText("de " + data.credits().size() + " otorgados");

            BigDecimal pending = active.stream()
                    .map(this::balance)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            portfolioValue.setText(Formats.money(pending));

            long overdue = data.credits().stream().filter(c -> isOverdue(c, today)).count();
            overdueValue.setText(String.valueOf(overdue));

            /* Créditos vencidos o que vencen en los próximos días, más urgentes primero */
            List<Credit> due = active.stream()
                    .filter(c -> c.endDate() != null && !c.endDate().isAfter(today.plusDays(DUE_SOON_DAYS)))
                    .filter(c -> balance(c) != null && balance(c).signum() > 0)
                    .sorted(Comparator.comparing(Credit::endDate))
                    .toList();
            dueTable.getItems().setAll(due);
            dueTable.setPlaceholder(placeholder("No hay créditos por vencer en los próximos " + DUE_SOON_DAYS + " días"));
        }

        if (data.payments() == null) {
            collectedTodayValue.setText("—");
            collectedTodayHint.setText("sin acceso");
            recentTable.setPlaceholder(placeholder("Sin acceso a pagos"));
        } else {
            List<Payment> todayPayments = data.payments().stream()
                    .filter(p -> today.equals(p.paymentDate()))
                    .toList();
            BigDecimal collected = todayPayments.stream()
                    .map(Payment::amount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            collectedTodayValue.setText(Formats.money(collected));
            collectedTodayHint.setText(todayPayments.size() + " pago" + (todayPayments.size() == 1 ? "" : "s"));

            List<Payment> recent = data.payments().stream()
                    .sorted(Comparator.comparing(Payment::createdAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(10)
                    .toList();
            recentTable.getItems().setAll(recent);
            recentTable.setPlaceholder(placeholder("Aún no hay pagos registrados"));
        }

        if (data.firstError() != null && data.clients() == null && data.credits() == null && data.payments() == null) {
            showNotice(Errors.describe(data.firstError()));
        } else {
            noticeLabel.setVisible(false);
        }
    }

    private boolean isOverdue(Credit c, LocalDate today) {
        if (c.status() == CreditStatus.OVERDUE) return true;
        if (!c.isActive() || c.endDate() == null || !c.endDate().isBefore(today)) return false;
        BigDecimal balance = balance(c);
        return balance != null && balance.signum() > 0;
    }

    private BigDecimal balance(Credit c) {
        if (c.totalAmount() == null) return null;
        return c.totalAmount().subtract(paidByCredit.getOrDefault(c.id(), BigDecimal.ZERO)).max(BigDecimal.ZERO);
    }

    private String clientName(Long clientId) {
        Client client = clients.get(clientId);
        return client == null ? "Cliente #" + clientId : client.fullName();
    }

    private String clientOfPayment(Payment p) {
        Credit credit = credits.get(p.creditId());
        return credit == null ? "Crédito #" + p.creditId() : clientName(credit.clientId());
    }

    private void showNotice(String message) {
        noticeLabel.setText(message);
        noticeLabel.setVisible(true);
    }

    private static Label placeholder(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("table-placeholder");
        return label;
    }

    /* Datos descargados en segundo plano; null = no se pudo consultar */
    private record Snapshot(List<Client> clients, List<Credit> credits, List<Payment> payments,
                            Throwable firstError, Throwable sessionError) {

        static Snapshot fetch() {
            ApiClient api = ApiClient.getInstance();
            Throwable[] errors = new Throwable[2];
            List<Client> clients = tryGet(() -> api.getList("/client", Client.class), errors);
            List<Credit> credits = tryGet(() -> api.getList("/credit", Credit.class), errors);
            List<Payment> payments = tryGet(() -> api.getList("/payment", Payment.class), errors);
            return new Snapshot(clients, credits, payments, errors[0], errors[1]);
        }

        private static <T> List<T> tryGet(java.util.concurrent.Callable<List<T>> call, Throwable[] errors) {
            try {
                return call.call();
            } catch (Exception e) {
                if (errors[0] == null) errors[0] = e;
                if (e instanceof ApiClient.UnauthorizedException) errors[1] = e;
                return null;
            }
        }
    }
}
