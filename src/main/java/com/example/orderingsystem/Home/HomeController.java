package com.example.orderingsystem.Home;

import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Order.OrderDAO;
import com.example.orderingsystem.Order.OrderDetail;
import com.example.orderingsystem.concurrent.BackgroundRefreshService;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HomeController — with automatic Reservation Monitor refresh.
 *
 * Auto-refresh strategy:
 *  - Orders:      Handled by AppCache ObservableList listener (BackgroundRefreshService)
 *  - Reservations: Scheduled every 10 s via reservationRefreshScheduler
 *  - Calendar:    Refreshed every 30 s via calendarRefreshScheduler
 *
 * Both schedulers use AtomicBoolean in-flight guards (same pattern as
 * BackgroundRefreshService) to skip a tick if the previous DB fetch
 * hasn't finished yet — safe on slow/free-tier Supabase connections.
 */
public class HomeController {

    // ── FXML fields ───────────────────────────────────────────────────────────

    @FXML private VBox       reservationList;
    @FXML private TextField  reservationSearchField;
    @FXML private VBox       orderMonitorList;
    @FXML private Label      ordersCountLabel;
    @FXML private Label      reservationsCountLabel;
    @FXML private GridPane   calendarGrid;
    @FXML private Label      monthYearLabel;
    @FXML private Label      selectedDateLabel;
    @FXML private VBox       calendarReservationList;

    // ── State ─────────────────────────────────────────────────────────────────

    private YearMonth   currentYearMonth = YearMonth.now();
    private Set<String> reservationDates = new HashSet<>();

    // ── Background refresh schedulers ─────────────────────────────────────────

    /** Refreshes the Reservation Monitor panel every 10 seconds. */
    private ScheduledExecutorService reservationRefreshScheduler;

    /** Refreshes the calendar reservation-date markers every 30 seconds. */
    private ScheduledExecutorService calendarRefreshScheduler;

    /** In-flight guard — skips tick if previous reservation fetch is still running. */
    private final AtomicBoolean reservationInFlight = new AtomicBoolean(false);

    /** In-flight guard — skips tick if previous calendar fetch is still running. */
    private final AtomicBoolean calendarInFlight    = new AtomicBoolean(false);

    // ═════════════════════════════════════════════════════════════════════════
    // Initialization
    // ═════════════════════════════════════════════════════════════════════════

    @FXML
    public void initialize() {

        // 1. Orders Monitor — reactive via AppCache ObservableList
        AppCache.getInstance().getActiveOrders().addListener(
                (ListChangeListener<Order>) change -> rebuildOrderMonitor());
        rebuildOrderMonitor();

        // 2. Reservation Monitor — initial load + start auto-refresh
        loadReservations();
        startReservationAutoRefresh();

        // 3. Stats counter
        updateStats();

        // 4. Calendar — initial load + start auto-refresh
        loadReservationDates();
        buildCalendar();
        startCalendarAutoRefresh();

        // 5. Search field
        if (reservationSearchField != null) {
            reservationSearchField.textProperty().addListener(
                    (obs, oldVal, newVal) -> filterReservations(newVal.trim()));
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Auto-refresh — Reservation Monitor (every 10 s)
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Starts the background scheduler that keeps the Reservation Monitor
     * panel current without any manual Refresh button click.
     *
     * Interval: 10 seconds (initial delay: 10 s to avoid DB hammering at startup).
     * Uses an in-flight guard so overlapping requests are silently skipped.
     */
    private void startReservationAutoRefresh() {
        if (reservationRefreshScheduler != null && !reservationRefreshScheduler.isShutdown()) {
            return; // already running
        }

        reservationRefreshScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "POS-ReservationMonitorRefresh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });

        reservationRefreshScheduler.scheduleAtFixedRate(() -> {
            // In-flight guard: skip tick if previous fetch hasn't finished
            if (reservationInFlight.compareAndSet(false, true)) {
                try {
                    String currentSearch = getCurrentSearchKeyword();
                    List<Reservation> fresh = getActiveReservations();

                    // Apply search filter if one is active
                    if (currentSearch != null && !currentSearch.isEmpty()) {
                        String kw = currentSearch.toLowerCase();
                        fresh.removeIf(r -> r.name == null || !r.name.toLowerCase().contains(kw));
                    }

                    final List<Reservation> toRender = fresh;
                    javafx.application.Platform.runLater(() -> rebuildReservationList(toRender));

                } catch (Exception e) {
                    System.err.println("[ReservationRefresh] Error: " + e.getMessage());
                } finally {
                    reservationInFlight.set(false);
                }
            }
            // else: previous tick still running — skip this one silently
        }, 10, 10, TimeUnit.SECONDS);
    }

    /**
     * Starts the background scheduler that keeps the calendar reservation-date
     * markers current (highlights which days have reservations).
     *
     * Interval: 30 seconds (reservation dates don't change as frequently as
     * the reservation list itself).
     */
    private void startCalendarAutoRefresh() {
        if (calendarRefreshScheduler != null && !calendarRefreshScheduler.isShutdown()) {
            return;
        }

        calendarRefreshScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "POS-CalendarAutoRefresh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });

        calendarRefreshScheduler.scheduleAtFixedRate(() -> {
            if (calendarInFlight.compareAndSet(false, true)) {
                try {
                    Set<String> dates = fetchReservationDatesFromDb();
                    javafx.application.Platform.runLater(() -> {
                        reservationDates = dates;
                        buildCalendar();
                    });
                } catch (Exception e) {
                    System.err.println("[CalendarRefresh] Error: " + e.getMessage());
                } finally {
                    calendarInFlight.set(false);
                }
            }
        }, 30, 30, TimeUnit.SECONDS);
    }

    /**
     * Stops both background schedulers.
     * Call this from Application.stop() or when the user logs out.
     * It is safe to call even if the schedulers were never started.
     */
    public void stopAutoRefresh() {
        shutdownScheduler(reservationRefreshScheduler, "ReservationMonitor");
        shutdownScheduler(calendarRefreshScheduler,    "Calendar");
    }

    private void shutdownScheduler(ScheduledExecutorService svc, String name) {
        if (svc == null || svc.isShutdown()) return;
        svc.shutdown();
        try {
            if (!svc.awaitTermination(2, TimeUnit.SECONDS)) {
                svc.shutdownNow();
            }
        } catch (InterruptedException e) {
            svc.shutdownNow();
            Thread.currentThread().interrupt();
        }
        System.out.println("[HomeController] " + name + " auto-refresh stopped.");
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Orders Monitor — reactive to AppCache
    // ═════════════════════════════════════════════════════════════════════════

    private void rebuildOrderMonitor() {
        if (orderMonitorList == null) return;
        orderMonitorList.getChildren().clear();

        List<Order> orders = AppCache.getInstance().getActiveOrders();
        if (orders.isEmpty()) {
            Label empty = new Label("No active orders.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
            orderMonitorList.getChildren().add(empty);
        } else {
            for (Order o : orders) {
                orderMonitorList.getChildren().add(createOrderCard(o));
            }
        }
        updateStats();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Stats
    // ═════════════════════════════════════════════════════════════════════════

    private void updateStats() {
        long todayOrders = AppCache.getInstance().getActiveOrders().stream()
                .filter(o -> o.getOrderDate().toLocalDate().equals(LocalDate.now()))
                .count();
        if (ordersCountLabel != null) ordersCountLabel.setText(String.valueOf(todayOrders));

        Thread t = new Thread(() -> {
            String sql = "SELECT COUNT(*) FROM Reservation WHERE " +
                    "(STATUS_OF_ORDER != 'Completed' AND STATUS_OF_ORDER != 'Cancelled') " +
                    "OR STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = ''";
            try (Connection conn = DatabaseConnection.getConnection();
                 Statement stmt  = conn.createStatement();
                 ResultSet rs    = stmt.executeQuery(sql)) {
                if (rs.next()) {
                    final int count = rs.getInt(1);
                    javafx.application.Platform.runLater(() -> {
                        if (reservationsCountLabel != null)
                            reservationsCountLabel.setText(String.valueOf(count));
                    });
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, "POS-StatsQuery");
        t.setDaemon(true);
        t.start();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Order card
    // ═════════════════════════════════════════════════════════════════════════

    private VBox createOrderCard(Order o) {
        VBox card = new VBox(6);
        String borderColor = "Completed".equals(o.getStatus()) ? "#96F3B6"
                : "Cancelled".equals(o.getStatus()) ? "#FECACA" : "#000000";
        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: " + borderColor + ";" +
                        "-fx-border-width: 4; -fx-padding: 12;" +
                        "-fx-border-radius: 10; -fx-background-radius: 10;");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label orderIdLabel = new Label("Order #" + o.getId());
        orderIdLabel.setStyle("-fx-text-fill: black; -fx-font-weight: bold; -fx-font-size: 13;");
        HBox.setHgrow(orderIdLabel, Priority.ALWAYS);

        Label statusChip = new Label(o.getStatus() == null ? "Pending" : o.getStatus());
        String chipBg = "Completed".equals(o.getStatus()) ? "#dcfce7"
                : "Cancelled".equals(o.getStatus()) ? "#fee2e2" : "#fef3c7";
        String chipFg = "Completed".equals(o.getStatus()) ? "#166534"
                : "Cancelled".equals(o.getStatus()) ? "#991b1b" : "#92400e";
        statusChip.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                "-fx-background-radius: 20; -fx-background-color: " + chipBg + "; -fx-text-fill: " + chipFg + ";");
        headerRow.getChildren().addAll(orderIdLabel, statusChip);

        String customer = (o.getCustomerName() == null || o.getCustomerName().isBlank())
                ? "Unknown" : o.getCustomerName();
        Label customerLabel = new Label("Customer: " + customer);
        customerLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #374151;");

        Label dateLabel = new Label("Time: " + o.getOrderDate().format(fmt));
        dateLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label totalLabel = new Label(String.format("Total: P%.2f", o.getTotalAmount()));
        totalLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn = new Button("View Items");
        viewBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: white;" +
                "-fx-font-size: 11px; -fx-padding: 5 10; -fx-background-radius: 7; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showOrderItemsWindow(o));

        Button completeBtn = new Button("Complete");
        completeBtn.setStyle("-fx-background-color: green; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10; -fx-background-radius: 7; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle("-fx-background-color: red; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10; -fx-background-radius: 7; -fx-cursor: hand;");

        boolean isDone = "Completed".equals(o.getStatus()) || "Cancelled".equals(o.getStatus());
        if (isDone) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
        }

        completeBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Completed");
            OrderDAO.deductInventoryByOrderId(o.getId());
            AppCache.getInstance().updateOrderStatusInCache(o.getId(), "Completed");
            BackgroundRefreshService.getInstance().forceRefreshInventory();
            statusChip.setText("Completed");
            statusChip.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                    "-fx-background-radius: 20; -fx-background-color: #dcfce7; -fx-text-fill: #166534;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        cancelBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Cancelled");
            AppCache.getInstance().updateOrderStatusInCache(o.getId(), "Cancelled");
            statusChip.setText("Cancelled");
            statusChip.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                    "-fx-background-radius: 20; -fx-background-color: #fee2e2; -fx-text-fill: #991b1b;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        card.getChildren().addAll(headerRow, customerLabel, dateLabel, totalLabel, buttons);
        return card;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Order items window
    // ═════════════════════════════════════════════════════════════════════════

    private void showOrderItemsWindow(Order o) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Order #" + o.getId() + " - Items");

        List<OrderDetail> details = OrderDAO.getOrderDetails(o.getId());
        VBox layout = new VBox(8);
        layout.setStyle("-fx-padding: 20;");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");
        Label header = new Label("Order #" + o.getId() + "  |  " + o.getOrderDate().format(fmt));
        header.setStyle("-fx-font-weight: bold; -fx-font-size: 14;");
        layout.getChildren().add(header);

        if (details.isEmpty()) {
            layout.getChildren().add(new Label("No items found for this order."));
        } else {
            for (OrderDetail d : details) {
                String line = String.format("%-20s x%-3d  P%.2f  ->  P%.2f",
                        d.getFoodName(), d.getQuantity(), d.getPrice(), d.getSubtotal());
                Label item = new Label(line);
                item.setStyle("-fx-font-family: monospace; -fx-font-size: 12;");
                layout.getChildren().add(item);
            }
        }

        Label totalLine = new Label(String.format("%-28s P%.2f", "TOTAL:", o.getTotalAmount()));
        totalLine.setStyle("-fx-font-family: monospace; -fx-font-size: 13; -fx-font-weight: bold; -fx-padding: 6 0 0 0;");
        layout.getChildren().add(new Separator());
        layout.getChildren().add(totalLine);

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> stage.close());
        layout.getChildren().add(closeBtn);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        stage.setScene(new Scene(scroll, 420, 320));
        stage.showAndWait();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Manual refresh handler (Refresh button in FXML header)
    // ═════════════════════════════════════════════════════════════════════════

    @FXML
    private void handleRefreshOrders() {
        BackgroundRefreshService.getInstance().forceRefreshAll();
        loadReservations();          // immediate reservation refresh
        loadReservationDates();      // immediate calendar refresh
        buildCalendar();
        updateStats();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Reservation Monitor — load / filter / render
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Loads reservations on a background thread and renders them.
     * Called on initialize() and by the manual Refresh button.
     * The auto-refresh scheduler calls the same path every 10 seconds.
     */
    private void loadReservations() {
        if (reservationList == null) return;
        Thread t = new Thread(() -> {
            List<Reservation> reservations = getActiveReservations();
            javafx.application.Platform.runLater(() -> rebuildReservationList(reservations));
        }, "POS-LoadReservations");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Rebuilds the reservation list VBox with the provided data.
     * MUST be called on the FX thread.
     */
    private void rebuildReservationList(List<Reservation> reservations) {
        if (reservationList == null) return;
        reservationList.getChildren().clear();
        if (reservations.isEmpty()) {
            Label empty = new Label("No active reservations.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
            reservationList.getChildren().add(empty);
            return;
        }
        for (Reservation r : reservations) {
            reservationList.getChildren().add(createCard(r));
        }
    }

    private void filterReservations(String keyword) {
        if (reservationList == null) return;
        Thread t = new Thread(() -> {
            List<Reservation> reservations = getActiveReservations();
            if (!keyword.isEmpty()) {
                reservations.removeIf(r ->
                        r.name == null || !r.name.toLowerCase().contains(keyword.toLowerCase()));
            }
            final List<Reservation> finalList = reservations;
            javafx.application.Platform.runLater(() -> {
                reservationList.getChildren().clear();
                if (finalList.isEmpty()) {
                    Label empty = new Label(keyword.isEmpty()
                            ? "No active reservations."
                            : "No reservations found for \"" + keyword + "\"");
                    empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
                    reservationList.getChildren().add(empty);
                    return;
                }
                for (Reservation r : finalList) reservationList.getChildren().add(createCard(r));
            });
        }, "POS-FilterReservations");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleClearSearch() {
        if (reservationSearchField != null) reservationSearchField.clear();
        loadReservations();
    }

    /**
     * Returns the current text in the search field, or empty string if null.
     * Called from the background scheduler thread — read is safe on any thread.
     */
    private String getCurrentSearchKeyword() {
        if (reservationSearchField == null) return "";
        // TextField.getText() is safe to call off the FX thread for reading
        String text = reservationSearchField.getText();
        return text == null ? "" : text.trim();
    }

    private List<Reservation> getActiveReservations() {
        List<Reservation> list = new ArrayList<>();
        String sql = "SELECT * FROM Reservation WHERE " +
                "(STATUS_OF_ORDER != 'Completed' OR STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '') " +
                "ORDER BY ID ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                Reservation r  = new Reservation();
                r.id           = rs.getInt("ID");
                r.name         = rs.getString("NAME_OF_CLIENT");
                r.type         = rs.getString("TYPE_OF_RESERVATION");
                r.date         = rs.getString("DATE");
                r.orderPackage = rs.getInt("ORDER_PACKAGE");
                r.totalGuests  = rs.getInt("TOTAL_GUESTS");
                r.address      = rs.getString("ADDRESS");
                r.status       = rs.getString("STATUS_OF_ORDER");
                r.price        = rs.getDouble("PRICE");
                r.paymentType  = rs.getString("PAYMENT_TYPE");
                r.amountPaid   = rs.getDouble("AMOUNT_PAID");
                r.balance      = rs.getDouble("BALANCE");
                list.add(r);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Calendar
    // ═════════════════════════════════════════════════════════════════════════

    private void loadReservationDates() {
        Thread t = new Thread(() -> {
            Set<String> dates = fetchReservationDatesFromDb();
            javafx.application.Platform.runLater(() -> {
                reservationDates = dates;
                buildCalendar();
            });
        }, "POS-LoadReservationDates");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Fetches all reservation dates from the DB.
     * Extracted into its own method so both loadReservationDates() and
     * the calendar auto-refresh scheduler can call it without code duplication.
     */
    private Set<String> fetchReservationDatesFromDb() {
        Set<String> dates = new HashSet<>();
        String sql = "SELECT DISTINCT SUBSTRING(DATE, 1, 10) as res_date FROM Reservation " +
                "WHERE STATUS_OF_ORDER != 'Cancelled' OR STATUS_OF_ORDER IS NULL";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String d = rs.getString("res_date");
                if (d != null) dates.add(d);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return dates;
    }

    private void buildCalendar() {
        if (calendarGrid == null) return;
        calendarGrid.getChildren().clear();

        monthYearLabel.setText(
                currentYearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                        + " " + currentYearMonth.getYear());

        String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        for (int i = 0; i < days.length; i++) {
            Label dayHeader = new Label(days[i]);
            dayHeader.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #9ca3af; -fx-alignment: center;");
            dayHeader.setMinWidth(38);
            dayHeader.setAlignment(Pos.CENTER);
            calendarGrid.add(dayHeader, i, 0);
        }

        LocalDate firstDay  = currentYearMonth.atDay(1);
        int startCol        = firstDay.getDayOfWeek().getValue() % 7;
        int daysInMonth     = currentYearMonth.lengthOfMonth();
        int row = 1, col    = startCol;

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date          = currentYearMonth.atDay(day);
            String dateStr          = date.toString();
            boolean hasReservation  = reservationDates.contains(dateStr);
            boolean isToday         = date.equals(LocalDate.now());

            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setMinWidth(38);
            dayLabel.setMinHeight(32);
            dayLabel.setAlignment(Pos.CENTER);

            String base = "-fx-font-size: 12px; -fx-background-radius: 6; -fx-cursor: hand; -fx-alignment: center;";
            if (isToday && hasReservation)
                dayLabel.setStyle(base + "-fx-background-color: #000000; -fx-text-fill: white; -fx-font-weight: bold;");
            else if (isToday)
                dayLabel.setStyle(base + "-fx-background-color: black; -fx-font-weight: bold; -fx-text-fill: white;");
            else if (hasReservation)
                dayLabel.setStyle(base + "-fx-background-color: #d1d5db; -fx-text-fill: #000000; -fx-font-weight: bold;");
            else
                dayLabel.setStyle(base + "-fx-background-color: transparent; -fx-text-fill: #6b7280;");

            if (hasReservation) {
                dayLabel.setOnMouseClicked(e -> showReservationsForDate(dateStr));
                Tooltip.install(dayLabel, new Tooltip("View reservations on " + dateStr));
            }

            calendarGrid.add(dayLabel, col, row);
            col++;
            if (col > 6) { col = 0; row++; }
        }
    }

    private void showReservationsForDate(String dateStr) {
        if (calendarReservationList == null) return;
        calendarReservationList.getChildren().clear();
        selectedDateLabel.setText("Loading...");

        Thread t = new Thread(() -> {
            List<Object[]> rows = new ArrayList<>();
            String sql = "SELECT * FROM Reservation WHERE SUBSTRING(DATE, 1, 10) = ? " +
                    "AND (STATUS_OF_ORDER != 'Cancelled' OR STATUS_OF_ORDER IS NULL) ORDER BY DATE ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, dateStr);
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    rows.add(new Object[]{
                            rs.getInt("ID"), rs.getString("TYPE_OF_RESERVATION"),
                            rs.getString("NAME_OF_CLIENT"), rs.getString("DATE"),
                            rs.getString("STATUS_OF_ORDER")
                    });
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }

            javafx.application.Platform.runLater(() -> {
                selectedDateLabel.setText("Reservations on " + dateStr + ":");
                calendarReservationList.getChildren().clear();

                if (rows.isEmpty()) {
                    Label none = new Label("No reservations found for this date.");
                    none.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 11px;");
                    calendarReservationList.getChildren().add(none);
                    return;
                }

                for (Object[] row : rows) {
                    int    id     = (int)    row[0];
                    String type   = (String) row[1];
                    String name   = (String) row[2];
                    String time   = (String) row[3];
                    String status = (String) row[4];
                    String timeOnly = time != null && time.length() > 10 ? time.substring(11) : "";

                    HBox entry = new HBox(8);
                    entry.setStyle("-fx-background-color: #f9fafb; -fx-padding: 6 8;" +
                            "-fx-background-radius: 6; -fx-border-color: #e5e7eb;" +
                            "-fx-border-width: 1; -fx-border-radius: 6;");
                    entry.setAlignment(Pos.CENTER_LEFT);

                    Label typeTag = new Label(type == null ? "?" : type.toUpperCase());
                    String tagBg  = "EVENT".equalsIgnoreCase(type) ? "#000000" : "#22c55e";
                    typeTag.setStyle("-fx-font-size: 9px; -fx-font-weight: bold; " +
                            "-fx-background-color: " + tagBg + "; -fx-text-fill: white; " +
                            "-fx-padding: 2 5; -fx-background-radius: 4;");

                    Label nameLabel = new Label(name);
                    nameLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: black; ");
                    HBox.setHgrow(nameLabel, Priority.ALWAYS);

                    Label timeLabel = new Label(timeOnly);
                    timeLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #6b7280;");

                    String statusColor = "Completed".equals(status) ? "#27ae60" : "#e67e00";
                    Label statusLabel  = new Label(status == null || status.isEmpty() ? "Pending" : status);
                    statusLabel.setStyle("-fx-font-size: 9px; -fx-text-fill: " + statusColor + ";");

                    Button viewInfoBtn = new Button("Info");
                    viewInfoBtn.setStyle("-fx-font-size: 9px; -fx-background-color: #000000;" +
                            "-fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 2 6;" +
                            "-fx-text-fill: white;" );
                    viewInfoBtn.setOnAction(e -> showCalendarReservationInfo(id));

                    entry.getChildren().addAll(typeTag, nameLabel, timeLabel, statusLabel, viewInfoBtn);
                    calendarReservationList.getChildren().add(entry);
                }
            });
        }, "POS-ShowReservationsForDate");
        t.setDaemon(true);
        t.start();
    }

    @FXML private void handlePrevMonth() {
        currentYearMonth = currentYearMonth.minusMonths(1);
        loadReservationDates();
        if (calendarReservationList != null) calendarReservationList.getChildren().clear();
        if (selectedDateLabel != null) selectedDateLabel.setText("Click a highlighted date to view reservations");
    }

    @FXML private void handleNextMonth() {
        currentYearMonth = currentYearMonth.plusMonths(1);
        loadReservationDates();
        if (calendarReservationList != null) calendarReservationList.getChildren().clear();
        if (selectedDateLabel != null) selectedDateLabel.setText("Click a highlighted date to view reservations");
    }

    private void showCalendarReservationInfo(int reservationId) {
        Thread t = new Thread(() -> {
            String sql = "SELECT * FROM Reservation WHERE ID = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, reservationId);
                ResultSet rs = stmt.executeQuery();
                if (rs.next()) {
                    String type = rs.getString("TYPE_OF_RESERVATION");
                    StringBuilder sb = new StringBuilder();
                    sb.append("Name        : ").append(rs.getString("NAME_OF_CLIENT")).append("\n");
                    sb.append("Type        : ").append(type == null ? "N/A" : type).append("\n");
                    sb.append("Date        : ").append(rs.getString("DATE")).append("\n");
                    String pkgName = rs.getString("PACKAGE_NAME");
                    int    pkgNum  = rs.getInt("ORDER_PACKAGE");
                    sb.append("Package     : ").append(
                            pkgName == null || pkgName.isEmpty() ? "Package " + pkgNum : pkgName).append("\n");
                    if (!"Food".equals(type))
                        sb.append("Total Guests: ").append(rs.getInt("TOTAL_GUESTS")).append("\n");
                    sb.append("Address     : ").append(rs.getString("ADDRESS")).append("\n");
                    String contact = rs.getString("CONTACT_NUMBER");
                    sb.append("Contact     : ").append(contact == null ? "N/A" : contact).append("\n");
                    String payment = rs.getString("PAYMENT_METHOD");
                    sb.append("Payment     : ").append(payment == null ? "N/A" : payment).append("\n");
                    String status = rs.getString("STATUS_OF_ORDER");
                    sb.append("Status      : ").append(status == null ? "Pending" : status).append("\n");
                    double price = rs.getDouble("PRICE");
                    sb.append("Price       : ").append(price <= 0 ? "Not set" : "P" + String.format("%,.2f", price)).append("\n");
                    String payType = rs.getString("PAYMENT_TYPE");
                    sb.append("Pay Type    : ").append(payType == null || payType.isEmpty() ? "Full" : payType).append("\n");
                    sb.append("Amount Paid : P").append(String.format("%,.2f", rs.getDouble("AMOUNT_PAID"))).append("\n");
                    double bal = rs.getDouble("BALANCE");
                    sb.append("Balance     : ").append(bal <= 0 ? "None" : "P" + String.format("%,.2f", bal)).append("\n");
                    if ("Food".equals(type)) {
                        String customOrder = rs.getString("CUSTOM_ORDER");
                        sb.append("Order       : ").append(customOrder == null ? "N/A" : customOrder).append("\n");
                    }
                    String notes = rs.getString("NOTES");
                    sb.append("Notes       : ").append(notes == null || notes.isEmpty() ? "None" : notes);

                    String finalInfo = sb.toString();
                    javafx.application.Platform.runLater(() -> {
                        Stage infoStage = new Stage();
                        infoStage.initModality(Modality.APPLICATION_MODAL);
                        infoStage.setTitle("Reservation Info");
                        infoStage.setResizable(false);

                        Label infoLabel = new Label(finalInfo);
                        infoLabel.setWrapText(true);
                        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 13; -fx-padding: 20;");

                        Button closeBtn = new Button("Close");
                        closeBtn.setOnAction(e -> infoStage.close());

                        VBox layout = new VBox(15, infoLabel, closeBtn);
                        layout.setStyle("-fx-padding: 20; -fx-alignment: center;");
                        infoStage.setScene(new Scene(layout, 420, 430));
                        infoStage.showAndWait();
                    });
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, "POS-CalendarResInfo");
        t.setDaemon(true);
        t.start();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Reservation card + complete / cancel
    // ═════════════════════════════════════════════════════════════════════════

    private VBox createCard(Reservation r) {
        VBox card = new VBox(5);

        String borderLeft;
        String borderColor;

        if ("Event".equalsIgnoreCase(r.type)) {
            borderLeft = "#000000";   // strong black accent
            borderColor = "#9ca3af";  // softer gray
        } else {
            borderLeft = "#22c55e";   // strong green accent
            borderColor = "#bbf7d0";  // softer green
        }

        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: " + borderColor + " " + borderColor + " " + borderColor + " " + borderLeft + ";" +
                        "-fx-border-width: 1 1 1 3; -fx-padding: 10 10 10 12;" +
                        "-fx-border-radius: 8; -fx-background-radius: 8;");

        String typeText = (r.type == null || r.type.isEmpty()) ? "UNKNOWN" : r.type.toUpperCase();
        String typeBg   = "EVENT".equals(typeText) ? "#000000" : "#22c55e";

        Label typeLabel = new Label(typeText);
        typeLabel.setStyle("-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 6;" +
                "-fx-background-radius: 4; -fx-background-color: " + typeBg + "; -fx-text-fill: white;");

        Label name = new Label("Client: " + r.name);
        name.setStyle("-fx-font-weight: bold; -fx-text-fill: black; -fx-font-size: 12;");

        Label date = new Label("Date: " + r.date);
        date.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label pkg = new Label("Pkg: " + (r.orderPackage > 0 ? "Package " + r.orderPackage : "-") +
                "  |  Guests: " + r.totalGuests);
        pkg.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label address = new Label("Addr: " + r.address);
        address.setStyle("-fx-font-size: 11; -fx-text-fill: #9ca3af;");

        String statusText  = (r.status == null || r.status.isEmpty()) ? "Pending" : r.status;
        Label status = new Label("* " + statusText);
        String statusColor = "Completed".equals(r.status) ? "#16a34a"
                : "Cancelled".equals(r.status) ? "#dc2626" : "#d97706";
        status.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + statusColor + ";");

        String paymentType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;
        Label paymentLabel;
        if ("Down".equals(paymentType) && r.balance > 0) {
            paymentLabel = new Label("Balance: P" + String.format("%,.2f", r.balance) + " remaining");
            paymentLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #d97706;");
        } else {
            paymentLabel = new Label("Fully Paid");
            paymentLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        }

        HBox buttons = new HBox(8);
        buttons.setPadding(new javafx.geometry.Insets(6, 0, 0, 0));
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn = new Button("Info");
        viewBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: white;" +
                "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 7 14; -fx-background-radius: 8; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showInfoWindow(r));

        Button completeBtn = new Button("Done");
        completeBtn.setStyle("-fx-background-color: #22c55e; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 7 14; -fx-background-radius: 8; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 7 14; -fx-background-radius: 8; -fx-cursor: hand;");

        if ("Completed".equals(r.status) || "Cancelled".equals(r.status)) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
        }

        completeBtn.setOnAction(e -> handleCompleteClick(r, status, paymentLabel, completeBtn, cancelBtn));
        cancelBtn.setOnAction(e -> markAsCancelled(r, status, cancelBtn, completeBtn));

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        card.getChildren().addAll(typeLabel, name, date, pkg, address, status, paymentLabel, buttons);
        return card;
    }

    private void handleCompleteClick(Reservation r, Label statusLabel, Label paymentLabel,
                                     Button completeBtn, Button cancelBtn) {
        String paymentType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;
        if ("Down".equals(paymentType) && r.balance > 0) {
            Stage payStage = new Stage();
            payStage.initModality(Modality.APPLICATION_MODAL);
            payStage.setTitle("Settle Remaining Balance");
            payStage.setResizable(false);

            Label title = new Label("Settle Remaining Balance");
            title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            Label info = new Label(r.name + " remaining balance:\nP" + String.format("%,.2f", r.balance));
            info.setStyle("-fx-font-size: 13px; -fx-text-fill: #6b7280;");
            info.setWrapText(true);
            Label inputLabel = new Label("Enter Amount Paid (P)");
            inputLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
            TextField amountField = new TextField();
            amountField.setPromptText("e.g. " + String.format("%.2f", r.balance));
            amountField.setPrefHeight(40);
            amountField.setStyle("-fx-font-size: 13px; -fx-background-radius: 8;" +
                    "-fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");
            Label errorLabel = new Label("");
            errorLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");

            Button confirmBtn = new Button("Confirm & Complete");
            confirmBtn.setPrefHeight(42);
            confirmBtn.setStyle("-fx-background-color: #22c55e; -fx-text-fill: white;" +
                    "-fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 8 16;");
            confirmBtn.setOnAction(e -> {
                String text = amountField.getText().trim();
                if (text.isEmpty()) { errorLabel.setText("Please enter an amount."); return; }
                double entered;
                try { entered = Double.parseDouble(text); }
                catch (NumberFormatException ex) { errorLabel.setText("Please enter a valid number."); return; }
                if (Math.abs(entered - r.balance) > 0.001) {
                    errorLabel.setText("Amount must exactly match: P" + String.format("%,.2f", r.balance));
                    return;
                }
                payStage.close();
                settleBalanceAndComplete(r, statusLabel, paymentLabel, completeBtn, cancelBtn);
            });

            Button cancelPayBtn = new Button("Cancel");
            cancelPayBtn.setPrefHeight(42);
            cancelPayBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                    "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
            cancelPayBtn.setOnAction(e -> payStage.close());

            HBox btnRow = new HBox(10, confirmBtn, cancelPayBtn);
            btnRow.setAlignment(Pos.CENTER_RIGHT);

            VBox layout = new VBox(12, title, info, inputLabel, amountField, errorLabel, btnRow);
            layout.setStyle("-fx-padding: 24; -fx-background-color: #ffffff;");
            payStage.setScene(new Scene(layout, 380, 280));
            payStage.showAndWait();
        } else {
            markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
        }
    }

    private void settleBalanceAndComplete(Reservation r, Label statusLabel, Label paymentLabel,
                                          Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            String sql = "UPDATE Reservation SET BALANCE = 0, AMOUNT_PAID = PRICE, PAYMENT_TYPE = 'Full' WHERE ID = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, r.id);
                stmt.executeUpdate();
                r.amountPaid  = r.price;
                r.balance     = 0;
                r.paymentType = "Full";
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR, "Failed to update payment status.").show());
                return;
            }
            javafx.application.Platform.runLater(() -> {
                paymentLabel.setText("Fully Paid");
                paymentLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
                markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
            });
        }, "POS-SettleBalance");
        t.setDaemon(true);
        t.start();
    }

    private void markAsCompleted(Reservation r, Label statusLabel, Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            String updateSql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed' WHERE ID = ?";
            String insertSql = "INSERT INTO History_Of_Reservation " +
                    "(NAME_OF_CLIENT, TYPE_OF_RESERVATION, DATE, ORDER_PACKAGE, TOTAL_GUESTS, " +
                    "ADDRESS, STATUS_OF_ORDER, PRICE, COMPLETED_DATE) VALUES (?, ?, ?, ?, ?, ?, 'Completed', ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection()) {
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, r.id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setString(1, r.name);   ps.setString(2, r.type);
                    ps.setString(3, r.date);   ps.setInt(4, r.orderPackage);
                    ps.setInt(5, r.totalGuests); ps.setString(6, r.address);
                    ps.setDouble(7, r.price);  ps.setString(8, LocalDate.now().toString());
                    ps.executeUpdate();
                }
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("* Completed");
                    statusLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
                    completeBtn.setDisable(true);
                    cancelBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR, "Failed to update reservation.").show());
            }
        }, "POS-CompleteReservation");
        t.setDaemon(true);
        t.start();
    }

    private void markAsCancelled(Reservation r, Label statusLabel, Button cancelBtn, Button completeBtn) {
        Thread t = new Thread(() -> {
            String sql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Cancelled' WHERE ID = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, r.id);
                stmt.executeUpdate();
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("* Cancelled");
                    statusLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
                    cancelBtn.setDisable(true);
                    completeBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR, "Failed to cancel reservation.").show());
            }
        }, "POS-CancelReservation");
        t.setDaemon(true);
        t.start();
    }

    private void showInfoWindow(Reservation r) {
        Stage infoStage = new Stage();
        infoStage.initModality(Modality.APPLICATION_MODAL);
        infoStage.setTitle("Reservation Info");

        String payType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;
        String info =
                "Name        : " + r.name + "\n" +
                        "Type        : " + (r.type == null ? "N/A" : r.type) + "\n" +
                        "Date        : " + r.date + "\n" +
                        "Package     : " + r.orderPackage + "\n" +
                        "Total Guests: " + r.totalGuests + "\n" +
                        "Address     : " + r.address + "\n" +
                        "Status      : " + (r.status == null || r.status.isEmpty() ? "Pending" : r.status) + "\n" +
                        "Price       : " + (r.price <= 0 ? "Not set" : "P" + String.format("%,.2f", r.price)) + "\n" +
                        "Pay Type    : " + payType + "\n" +
                        "Amount Paid : P" + String.format("%,.2f", r.amountPaid) + "\n" +
                        "Balance     : " + (r.balance <= 0 ? "None" : "P" + String.format("%,.2f", r.balance));

        Label infoLabel = new Label(info);
        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 13; -fx-padding: 20;");

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> infoStage.close());

        VBox layout = new VBox(15, infoLabel, closeBtn);
        layout.setStyle("-fx-padding: 20; -fx-alignment: center;");
        infoStage.setScene(new Scene(layout));
        infoStage.sizeToScene();
        infoStage.setResizable(false);
        infoStage.showAndWait();
    }

    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Reservation data class
    // ═════════════════════════════════════════════════════════════════════════

    public static class Reservation {
        int    id;
        String name, type, date, address, status;
        int    orderPackage, totalGuests;
        double price;
        String paymentMethod, notes, contact, customOrder, completedDate, packageName;
        String paymentType;
        double amountPaid, balance;
    }
}
