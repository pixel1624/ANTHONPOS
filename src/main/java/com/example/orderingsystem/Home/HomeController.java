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

    private ScheduledExecutorService reservationRefreshScheduler;
    private ScheduledExecutorService calendarRefreshScheduler;

    private final AtomicBoolean reservationInFlight = new AtomicBoolean(false);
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

    private void startReservationAutoRefresh() {
        if (reservationRefreshScheduler != null && !reservationRefreshScheduler.isShutdown()) {
            return;
        }

        reservationRefreshScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "POS-ReservationMonitorRefresh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });

        reservationRefreshScheduler.scheduleAtFixedRate(() -> {
            if (reservationInFlight.compareAndSet(false, true)) {
                try {
                    String currentSearch = getCurrentSearchKeyword();
                    List<Reservation> fresh = getActiveReservations();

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
        }, 10, 10, TimeUnit.SECONDS);
    }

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
    // Orders Monitor — rebuild combining regular orders + today's food reserves
    // ═════════════════════════════════════════════════════════════════════════

    private void rebuildOrderMonitor() {
        if (orderMonitorList == null) return;

        // Fetch today's food reservations on a background thread, then render
        Thread t = new Thread(() -> {
            List<Reservation> todayFoodReservations = getTodayFoodReservations();
            javafx.application.Platform.runLater(() -> {
                orderMonitorList.getChildren().clear();

                List<Order> orders = AppCache.getInstance().getActiveOrders();
                boolean hasContent = false;

                // ── PRIORITY SECTION: Today's Food Reservations (always on top) ──
                if (!todayFoodReservations.isEmpty()) {
                    // Section header
                    HBox foodResHeader = new HBox();
                    foodResHeader.setAlignment(Pos.CENTER_LEFT);
                    foodResHeader.setStyle(
                            "-fx-background-color: #22c55e; -fx-background-radius: 8;" +
                                    "-fx-padding: 6 12;");
                    Label foodResLabel = new Label("🍽  TODAY'S FOOD RESERVATIONS  —  PRIORITY");
                    foodResLabel.setStyle(
                            "-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: white;");
                    foodResHeader.getChildren().add(foodResLabel);
                    orderMonitorList.getChildren().add(foodResHeader);

                    for (Reservation r : todayFoodReservations) {
                        orderMonitorList.getChildren().add(createFoodReservationOrderCard(r));
                    }

                    // Divider between food reservations and regular orders
                    if (!orders.isEmpty()) {
                        HBox divider = new HBox();
                        divider.setAlignment(Pos.CENTER_LEFT);
                        divider.setStyle(
                                "-fx-background-color: #000000; -fx-background-radius: 8;" +
                                        "-fx-padding: 6 12; -fx-margin: 4 0;");
                        Label divLabel = new Label("🛒  REGULAR ORDERS TODAY");
                        divLabel.setStyle(
                                "-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: white;");
                        divider.getChildren().add(divLabel);
                        orderMonitorList.getChildren().add(divider);
                    }

                    hasContent = true;
                }

                // ── REGULAR ORDERS (FIFO — oldest first via AppCache order) ──
                if (!orders.isEmpty()) {
                    // Reverse so oldest (first in) appears at top
                    List<Order> fifoOrders = new ArrayList<>(orders);
                    Collections.reverse(fifoOrders);

                    for (Order o : fifoOrders) {
                        orderMonitorList.getChildren().add(createOrderCard(o));
                    }
                    hasContent = true;
                }

                if (!hasContent) {
                    Label empty = new Label("No active orders or food reservations today.");
                    empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
                    orderMonitorList.getChildren().add(empty);
                }

                updateStats();
            });
        }, "POS-RebuildOrderMonitor");
        t.setDaemon(true);
        t.start();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Fetch today's food reservations (not completed/cancelled)
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Returns food reservations where the reservation DATE is today
     * and status is not Completed or Cancelled.
     * These are pulled out of the Reservation Monitor and shown in Orders Monitor.
     */
    private List<Reservation> getTodayFoodReservations() {
        List<Reservation> list = new ArrayList<>();
        String today = LocalDate.now().toString(); // "yyyy-MM-dd"
        String sql =
                "SELECT * FROM Reservation " +
                        "WHERE TYPE_OF_RESERVATION = 'Food' " +
                        "AND SUBSTRING(DATE, 1, 10) = ? " +
                        "AND (STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '' " +
                        "     OR (STATUS_OF_ORDER != 'Completed' AND STATUS_OF_ORDER != 'Cancelled')) " +
                        "ORDER BY DATE ASC"; // oldest time first (FIFO)
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, today);
            ResultSet rs = ps.executeQuery();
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
                r.customOrder  = rs.getString("CUSTOM_ORDER");
                r.packageName  = rs.getString("PACKAGE_NAME");
                r.contact      = rs.getString("CONTACT_NUMBER");
                r.notes        = rs.getString("NOTES");
                list.add(r);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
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
            // Count active reservations EXCLUDING today's food reservations
            // (those are shown in orders monitor instead)
            String today = LocalDate.now().toString();
            String sql =
                    "SELECT COUNT(*) FROM Reservation WHERE " +
                            "(STATUS_OF_ORDER != 'Completed' AND STATUS_OF_ORDER != 'Cancelled') " +
                            "AND (STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '' " +
                            "     OR (STATUS_OF_ORDER != 'Completed' AND STATUS_OF_ORDER != 'Cancelled')) " +
                            "AND NOT (TYPE_OF_RESERVATION = 'Food' AND SUBSTRING(DATE, 1, 10) = ?)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, today);
                ResultSet rs = ps.executeQuery();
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
    // Order card (regular orders) — with payment method + notes added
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

        // ── Header row: Order ID + Status chip ──
        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label orderIdLabel = new Label("Order #" + o.getId());
        orderIdLabel.setStyle(
                "-fx-text-fill: black; -fx-font-weight: bold; -fx-font-size: 13;");
        HBox.setHgrow(orderIdLabel, Priority.ALWAYS);

        Label statusChip = new Label(o.getStatus() == null ? "Pending" : o.getStatus());
        String chipBg = "Completed".equals(o.getStatus()) ? "#dcfce7"
                : "Cancelled".equals(o.getStatus()) ? "#fee2e2" : "#fef3c7";
        String chipFg = "Completed".equals(o.getStatus()) ? "#166534"
                : "Cancelled".equals(o.getStatus()) ? "#991b1b" : "#92400e";
        statusChip.setStyle(
                "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                        "-fx-background-radius: 20; -fx-background-color: " + chipBg +
                        "; -fx-text-fill: " + chipFg + ";");
        headerRow.getChildren().addAll(orderIdLabel, statusChip);

        // ── Customer ──
        String customer = (o.getCustomerName() == null || o.getCustomerName().isBlank())
                ? "Unknown" : o.getCustomerName();
        Label customerLabel = new Label("👤  " + customer);
        customerLabel.setStyle(
                "-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #374151;");

        // ── Time ──
        Label dateLabel = new Label("🕐  " + o.getOrderDate().format(fmt));
        dateLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        // ── Total ──
        Label totalLabel = new Label(String.format("💰  Total: ₱%.2f", o.getTotalAmount()));
        totalLabel.setStyle(
                "-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        // ── Payment method ──
        String pm = (o.getPaymentMethod() == null || o.getPaymentMethod().isBlank())
                ? "Cash" : o.getPaymentMethod();
        String pmColor = "GCash".equalsIgnoreCase(pm) ? "#4a6cf7" : "#374151";
        String pmIcon  = "GCash".equalsIgnoreCase(pm) ? "📱" : "💵";
        Label paymentLabel = new Label(pmIcon + "  Payment: " + pm);
        paymentLabel.setStyle(
                "-fx-font-size: 11; -fx-text-fill: " + pmColor + "; -fx-font-weight: bold;");

        // ── GCash reference (only if GCash) ──
        if ("GCash".equalsIgnoreCase(pm) &&
                o.getGcashReference() != null && !o.getGcashReference().isBlank()) {
            Label gcashRef = new Label("🔖  Ref: " + o.getGcashReference());
            gcashRef.setStyle("-fx-font-size: 10; -fx-text-fill: #6b7280;");
            // added below after paymentLabel inside card
        }

        // ── Notes (only if present) ──
        Label notesLabel = null;
        if (o.getNotes() != null && !o.getNotes().isBlank()) {
            notesLabel = new Label("📝  " + o.getNotes());
            notesLabel.setStyle(
                    "-fx-font-size: 11; -fx-text-fill: #6b7280; -fx-font-style: italic;");
            notesLabel.setWrapText(true);
        }

        // ── Action buttons ──
        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn = new Button("View Items");
        viewBtn.setStyle(
                "-fx-background-color: #000000; -fx-text-fill: white;" +
                        "-fx-font-size: 11px; -fx-padding: 5 10;" +
                        "-fx-background-radius: 7; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showOrderItemsWindow(o));

        Button completeBtn = new Button("Complete");
        completeBtn.setStyle(
                "-fx-background-color: green; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10;" +
                        "-fx-background-radius: 7; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: red; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10;" +
                        "-fx-background-radius: 7; -fx-cursor: hand;");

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
            statusChip.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                            "-fx-background-radius: 20; -fx-background-color: #dcfce7;" +
                            "-fx-text-fill: #166534;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        cancelBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Cancelled");
            AppCache.getInstance().updateOrderStatusInCache(o.getId(), "Cancelled");
            statusChip.setText("Cancelled");
            statusChip.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                            "-fx-background-radius: 20; -fx-background-color: #fee2e2;" +
                            "-fx-text-fill: #991b1b;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);

        // ── Assemble card ──
        card.getChildren().addAll(headerRow, customerLabel, dateLabel, totalLabel, paymentLabel);

        // GCash ref row
        if ("GCash".equalsIgnoreCase(pm) &&
                o.getGcashReference() != null && !o.getGcashReference().isBlank()) {
            Label gcashRef = new Label("🔖  Ref: " + o.getGcashReference());
            gcashRef.setStyle("-fx-font-size: 10; -fx-text-fill: #6b7280;");
            card.getChildren().add(gcashRef);
        }

        if (notesLabel != null) card.getChildren().add(notesLabel);
        card.getChildren().add(buttons);

        return card;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Food Reservation Order Card (priority card for today's food reserves)
    // ═════════════════════════════════════════════════════════════════════════

    private VBox createFoodReservationOrderCard(Reservation r) {
        VBox card = new VBox(6);

        boolean isDone = "Completed".equals(r.status) || "Cancelled".equals(r.status);

        String borderColor = isDone
                ? ("Completed".equals(r.status) ? "#96F3B6" : "#FECACA")
                : "#22c55e";

        card.setStyle(
                "-fx-background-color: #f0fdf4;" +           // light green tint
                        "-fx-border-color: " + borderColor + ";" +
                        "-fx-border-width: 4; -fx-padding: 12;" +
                        "-fx-border-radius: 10; -fx-background-radius: 10;");

        // ── Header: PRIORITY badge + client name + status chip ──
        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        Label priorityBadge = new Label("⭐ FOOD RESERVE");
        priorityBadge.setStyle(
                "-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 7;" +
                        "-fx-background-radius: 20; -fx-background-color: #22c55e;" +
                        "-fx-text-fill: white;");

        HBox.setHgrow(priorityBadge, Priority.NEVER);

        Label nameLabel = new Label(r.name == null ? "Unknown" : r.name);
        nameLabel.setStyle(
                "-fx-font-size: 13; -fx-font-weight: bold; -fx-text-fill: black;");
        HBox.setHgrow(nameLabel, Priority.ALWAYS);

        String statusText = (r.status == null || r.status.isBlank()) ? "Pending" : r.status;
        String chipBg = "Completed".equals(r.status) ? "#dcfce7"
                : "Cancelled".equals(r.status) ? "#fee2e2" : "#dcfce7";
        String chipFg = "Completed".equals(r.status) ? "#166534"
                : "Cancelled".equals(r.status) ? "#991b1b" : "#166534";
        Label statusChip = new Label(statusText);
        statusChip.setStyle(
                "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                        "-fx-background-radius: 20; -fx-background-color: " + chipBg +
                        "; -fx-text-fill: " + chipFg + ";");

        headerRow.getChildren().addAll(priorityBadge, nameLabel, statusChip);

        // ── Time slot ──
        String timeOnly = "";
        if (r.date != null && r.date.length() > 10) timeOnly = r.date.substring(11);
        Label timeLabel = new Label("🕐  " + (timeOnly.isBlank() ? "No time set" : timeOnly));
        timeLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        // ── Contact ──
        if (r.contact != null && !r.contact.isBlank()) {
            Label contactLabel = new Label("📞  " + r.contact);
            contactLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
            card.getChildren();  // will add below
        }

        // ── Address ──
        Label addrLabel = new Label("📍  " + (r.address == null ? "N/A" : r.address));
        addrLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
        addrLabel.setWrapText(true);

        // ── Total ──
        Label totalLabel = new Label(String.format("💰  Total: ₱%,.2f", r.price));
        totalLabel.setStyle(
                "-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        // ── Payment type ──
        String payType = (r.paymentType == null || r.paymentType.isBlank()) ? "Full" : r.paymentType;
        String payIcon = "Down".equals(payType) ? "⚠️" : "✅";
        Label payLabel;
        if ("Down".equals(payType) && r.balance > 0) {
            payLabel = new Label(payIcon + "  Down Payment  |  Balance: ₱" +
                    String.format("%,.2f", r.balance));
            payLabel.setStyle(
                    "-fx-font-size: 11; -fx-text-fill: #d97706; -fx-font-weight: bold;");
        } else {
            payLabel = new Label("✅  Fully Paid");
            payLabel.setStyle(
                    "-fx-font-size: 11; -fx-text-fill: #16a34a; -fx-font-weight: bold;");
        }

        // ── Custom order items ──
        Label orderSummaryLabel = null;
        if (r.customOrder != null && !r.customOrder.isBlank()) {
            orderSummaryLabel = new Label("📋  " + r.customOrder.replace("\n", ", "));
            orderSummaryLabel.setStyle(
                    "-fx-font-size: 10; -fx-text-fill: #374151; -fx-font-style: italic;");
            orderSummaryLabel.setWrapText(true);
        }

        // ── Notes ──
        Label notesLabel = null;
        if (r.notes != null && !r.notes.isBlank()) {
            notesLabel = new Label("📝  " + r.notes);
            notesLabel.setStyle(
                    "-fx-font-size: 11; -fx-text-fill: #6b7280; -fx-font-style: italic;");
            notesLabel.setWrapText(true);
        }

        // ── Action buttons ──
        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn = new Button("View Items");
        viewBtn.setStyle(
                "-fx-background-color: #000000; -fx-text-fill: white;" +
                        "-fx-font-size: 11px; -fx-padding: 5 10;" +
                        "-fx-background-radius: 7; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showFoodReservationItemsWindow(r));

        Button completeBtn = new Button("Complete");
        completeBtn.setStyle(
                "-fx-background-color: green; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10;" +
                        "-fx-background-radius: 7; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: red; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10;" +
                        "-fx-background-radius: 7; -fx-cursor: hand;");

        if (isDone) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
        }

        completeBtn.setOnAction(e -> {
            markFoodReservationCompleted(r, statusChip, card, completeBtn, cancelBtn);
        });

        cancelBtn.setOnAction(e -> {
            markFoodReservationCancelled(r, statusChip, card, completeBtn, cancelBtn);
        });

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);

        // ── Assemble card ──
        card.getChildren().addAll(headerRow, timeLabel);

        if (r.contact != null && !r.contact.isBlank()) {
            Label contactLabel = new Label("📞  " + r.contact);
            contactLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
            card.getChildren().add(contactLabel);
        }

        card.getChildren().addAll(addrLabel, totalLabel, payLabel);
        if (orderSummaryLabel != null) card.getChildren().add(orderSummaryLabel);
        if (notesLabel != null) card.getChildren().add(notesLabel);
        card.getChildren().add(buttons);

        return card;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Complete / Cancel food reservation from Orders Monitor
    // ═════════════════════════════════════════════════════════════════════════

    private void markFoodReservationCompleted(Reservation r, Label statusChip,
                                              VBox card, Button completeBtn, Button cancelBtn) {
        // If down payment, settle balance first
        String payType = (r.paymentType == null || r.paymentType.isBlank()) ? "Full" : r.paymentType;
        if ("Down".equals(payType) && r.balance > 0) {
            Stage payStage = new Stage();
            payStage.initModality(Modality.APPLICATION_MODAL);
            payStage.setTitle("Settle Remaining Balance");
            payStage.setResizable(false);

            Label title = new Label("Settle Remaining Balance");
            title.setStyle(
                    "-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            Label info = new Label(r.name + " remaining balance:\n₱" +
                    String.format("%,.2f", r.balance));
            info.setStyle("-fx-font-size: 13px; -fx-text-fill: #6b7280;");
            info.setWrapText(true);

            Label inputLabel = new Label("Enter Amount Paid (₱)");
            inputLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
            TextField amountField = new TextField();
            amountField.setPromptText("e.g. " + String.format("%.2f", r.balance));
            amountField.setPrefHeight(40);
            amountField.setStyle(
                    "-fx-font-size: 13px; -fx-background-radius: 8;" +
                            "-fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");
            Label errorLabel = new Label("");
            errorLabel.setStyle(
                    "-fx-font-size: 12px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");

            Button confirmBtn = new Button("Confirm & Complete");
            confirmBtn.setPrefHeight(42);
            confirmBtn.setStyle(
                    "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                            "-fx-font-size: 13px; -fx-font-weight: bold;" +
                            "-fx-background-radius: 8; -fx-padding: 8 16;");
            confirmBtn.setOnAction(ev -> {
                String text = amountField.getText().trim();
                if (text.isEmpty()) { errorLabel.setText("Please enter an amount."); return; }
                double entered;
                try { entered = Double.parseDouble(text); }
                catch (NumberFormatException ex) {
                    errorLabel.setText("Please enter a valid number."); return;
                }
                if (Math.abs(entered - r.balance) > 0.001) {
                    errorLabel.setText("Amount must exactly match: ₱" +
                            String.format("%,.2f", r.balance));
                    return;
                }
                payStage.close();
                doCompleteFoodReservation(r, statusChip, card, completeBtn, cancelBtn, true);
            });

            Button cancelPayBtn = new Button("Cancel");
            cancelPayBtn.setPrefHeight(42);
            cancelPayBtn.setStyle(
                    "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                            "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
            cancelPayBtn.setOnAction(ev -> payStage.close());

            HBox btnRow = new HBox(10, confirmBtn, cancelPayBtn);
            btnRow.setAlignment(Pos.CENTER_RIGHT);

            VBox layout = new VBox(12, title, info, inputLabel, amountField, errorLabel, btnRow);
            layout.setStyle("-fx-padding: 24; -fx-background-color: #ffffff;");
            payStage.setScene(new Scene(layout, 380, 280));
            payStage.showAndWait();
        } else {
            doCompleteFoodReservation(r, statusChip, card, completeBtn, cancelBtn, false);
        }
    }

    private void doCompleteFoodReservation(Reservation r, Label statusChip,
                                           VBox card, Button completeBtn, Button cancelBtn,
                                           boolean settleBalance) {
        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection()) {
                if (settleBalance) {
                    String settleSql =
                            "UPDATE Reservation SET BALANCE = 0, " +
                                    "AMOUNT_PAID = PRICE, PAYMENT_TYPE = 'Full' WHERE ID = ?";
                    try (PreparedStatement ps = conn.prepareStatement(settleSql)) {
                        ps.setInt(1, r.id);
                        ps.executeUpdate();
                    }
                }

                String updateSql =
                        "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed' WHERE ID = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, r.id);
                    ps.executeUpdate();
                }

                String insertSql =
                        "INSERT INTO History_Of_Reservation " +
                                "(NAME_OF_CLIENT, TYPE_OF_RESERVATION, DATE, ORDER_PACKAGE, " +
                                "TOTAL_GUESTS, ADDRESS, STATUS_OF_ORDER, PRICE, COMPLETED_DATE) " +
                                "VALUES (?, ?, ?, ?, ?, ?, 'Completed', ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setString(1, r.name);
                    ps.setString(2, r.type);
                    ps.setString(3, r.date);
                    ps.setInt(4, r.orderPackage);
                    ps.setInt(5, r.totalGuests);
                    ps.setString(6, r.address);
                    ps.setDouble(7, r.price);
                    ps.setString(8, LocalDate.now().toString());
                    ps.executeUpdate();
                }

                javafx.application.Platform.runLater(() -> {
                    r.status = "Completed";
                    statusChip.setText("Completed");
                    statusChip.setStyle(
                            "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                                    "-fx-background-radius: 20; -fx-background-color: #dcfce7;" +
                                    "-fx-text-fill: #166534;");
                    card.setStyle(
                            "-fx-background-color: #f0fdf4;" +
                                    "-fx-border-color: #96F3B6;" +
                                    "-fx-border-width: 4; -fx-padding: 12;" +
                                    "-fx-border-radius: 10; -fx-background-radius: 10;");
                    completeBtn.setDisable(true);
                    cancelBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                });

            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR,
                                "Failed to complete reservation.").show());
            }
        }, "POS-CompleteFoodReserve");
        t.setDaemon(true);
        t.start();
    }

    private void markFoodReservationCancelled(Reservation r, Label statusChip,
                                              VBox card, Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            String sql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Cancelled' WHERE ID = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, r.id);
                ps.executeUpdate();
                javafx.application.Platform.runLater(() -> {
                    r.status = "Cancelled";
                    statusChip.setText("Cancelled");
                    statusChip.setStyle(
                            "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                                    "-fx-background-radius: 20; -fx-background-color: #fee2e2;" +
                                    "-fx-text-fill: #991b1b;");
                    card.setStyle(
                            "-fx-background-color: #fff5f5;" +
                                    "-fx-border-color: #FECACA;" +
                                    "-fx-border-width: 4; -fx-padding: 12;" +
                                    "-fx-border-radius: 10; -fx-background-radius: 10;");
                    completeBtn.setDisable(true);
                    cancelBtn.setDisable(true);
                    updateStats();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR,
                                "Failed to cancel reservation.").show());
            }
        }, "POS-CancelFoodReserve");
        t.setDaemon(true);
        t.start();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // View Items window for food reservation
    // ═════════════════════════════════════════════════════════════════════════

    private void showFoodReservationItemsWindow(Reservation r) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Food Reservation — " + r.name);

        VBox layout = new VBox(8);
        layout.setStyle("-fx-padding: 20;");

        Label header = new Label("📋  Food Reservation for: " + r.name);
        header.setStyle("-fx-font-weight: bold; -fx-font-size: 14;");

        String timeOnly = (r.date != null && r.date.length() > 10) ? r.date.substring(11) : "";
        Label dateLabel = new Label("📅  Date: " + (r.date != null ? r.date.substring(0, 10) : "N/A") +
                (timeOnly.isBlank() ? "" : "   🕐  " + timeOnly));
        dateLabel.setStyle("-fx-font-size: 12; -fx-text-fill: #6b7280;");

        Label addrLabel = new Label("📍  " + (r.address == null ? "N/A" : r.address));
        addrLabel.setStyle("-fx-font-size: 12; -fx-text-fill: #6b7280;");

        Label totalLine = new Label(String.format("💰  Total: ₱%,.2f", r.price));
        totalLine.setStyle("-fx-font-size: 13; -fx-font-weight: bold; -fx-text-fill: #059669;");

        layout.getChildren().addAll(header, dateLabel, addrLabel, new Separator(), totalLine);

        // Order items
        if (r.customOrder != null && !r.customOrder.isBlank()) {
            Label itemsHeader = new Label("Order Items:");
            itemsHeader.setStyle("-fx-font-weight: bold; -fx-font-size: 12; -fx-padding: 6 0 2 0;");
            layout.getChildren().add(itemsHeader);

            String[] items = r.customOrder.split("\n");
            for (String item : items) {
                Label itemLabel = new Label(item.trim());
                itemLabel.setStyle("-fx-font-size: 12; -fx-font-family: monospace;");
                layout.getChildren().add(itemLabel);
            }
        } else {
            Label noItems = new Label("No custom order details recorded.");
            noItems.setStyle("-fx-font-size: 12; -fx-text-fill: #9ca3af;");
            layout.getChildren().add(noItems);
        }

        if (r.notes != null && !r.notes.isBlank()) {
            layout.getChildren().add(new Separator());
            Label notesHeader = new Label("📝  Notes: " + r.notes);
            notesHeader.setStyle("-fx-font-size: 12; -fx-text-fill: #6b7280; -fx-font-style: italic;");
            notesHeader.setWrapText(true);
            layout.getChildren().add(notesHeader);
        }

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> stage.close());
        layout.getChildren().addAll(new Separator(), closeBtn);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        stage.setScene(new Scene(scroll, 420, 380));
        stage.showAndWait();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Order items window (regular orders)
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
                String line = String.format("%-20s x%-3d  ₱%.2f  ->  ₱%.2f",
                        d.getFoodName(), d.getQuantity(), d.getPrice(), d.getSubtotal());
                Label item = new Label(line);
                item.setStyle("-fx-font-family: monospace; -fx-font-size: 12;");
                layout.getChildren().add(item);
            }
        }

        Label totalLine = new Label(
                String.format("%-28s ₱%.2f", "TOTAL:", o.getTotalAmount()));
        totalLine.setStyle(
                "-fx-font-family: monospace; -fx-font-size: 13;" +
                        "-fx-font-weight: bold; -fx-padding: 6 0 0 0;");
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
    // Manual refresh
    // ═════════════════════════════════════════════════════════════════════════

    @FXML
    private void handleRefreshOrders() {
        BackgroundRefreshService.getInstance().forceRefreshAll();
        loadReservations();
        loadReservationDates();
        buildCalendar();
        updateStats();
        rebuildOrderMonitor(); // also refresh food reservations in orders monitor
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Reservation Monitor — load / filter / render
    // (food reservations dated TODAY are excluded — shown in Orders Monitor)
    // ═════════════════════════════════════════════════════════════════════════

    private void loadReservations() {
        if (reservationList == null) return;
        Thread t = new Thread(() -> {
            List<Reservation> reservations = getActiveReservations();
            javafx.application.Platform.runLater(() -> rebuildReservationList(reservations));
        }, "POS-LoadReservations");
        t.setDaemon(true);
        t.start();
    }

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
                for (Reservation r : finalList)
                    reservationList.getChildren().add(createCard(r));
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

    private String getCurrentSearchKeyword() {
        if (reservationSearchField == null) return "";
        String text = reservationSearchField.getText();
        return text == null ? "" : text.trim();
    }

    /**
     * Active reservations — excludes today's Food reservations
     * (those are shown in the Orders Monitor instead).
     */
    private List<Reservation> getActiveReservations() {
        List<Reservation> list = new ArrayList<>();
        String today = LocalDate.now().toString();
        String sql =
                "SELECT * FROM Reservation WHERE " +
                        "(STATUS_OF_ORDER != 'Completed' OR STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '') " +
                        "AND NOT (TYPE_OF_RESERVATION = 'Food' AND SUBSTRING(DATE, 1, 10) = ?) " +
                        "ORDER BY ID ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, today);
            ResultSet rs = ps.executeQuery();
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

    private Set<String> fetchReservationDatesFromDb() {
        Set<String> dates = new HashSet<>();
        String sql =
                "SELECT DISTINCT SUBSTRING(DATE, 1, 10) as res_date FROM Reservation " +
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
            dayHeader.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold;" +
                            "-fx-text-fill: #9ca3af; -fx-alignment: center;");
            dayHeader.setMinWidth(38);
            dayHeader.setAlignment(Pos.CENTER);
            calendarGrid.add(dayHeader, i, 0);
        }

        LocalDate firstDay  = currentYearMonth.atDay(1);
        int startCol        = firstDay.getDayOfWeek().getValue() % 7;
        int daysInMonth     = currentYearMonth.lengthOfMonth();
        int row = 1, col    = startCol;

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date         = currentYearMonth.atDay(day);
            String dateStr         = date.toString();
            boolean hasReservation = reservationDates.contains(dateStr);
            boolean isToday        = date.equals(LocalDate.now());

            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setMinWidth(38);
            dayLabel.setMinHeight(32);
            dayLabel.setAlignment(Pos.CENTER);

            String base = "-fx-font-size: 12px; -fx-background-radius: 6;" +
                    "-fx-cursor: hand; -fx-alignment: center;";
            if (isToday && hasReservation)
                dayLabel.setStyle(base +
                        "-fx-background-color: #000000; -fx-text-fill: white;" +
                        "-fx-font-weight: bold;");
            else if (isToday)
                dayLabel.setStyle(base +
                        "-fx-background-color: black; -fx-font-weight: bold;" +
                        "-fx-text-fill: white;");
            else if (hasReservation)
                dayLabel.setStyle(base +
                        "-fx-background-color: #d1d5db; -fx-text-fill: #000000;" +
                        "-fx-font-weight: bold;");
            else
                dayLabel.setStyle(base +
                        "-fx-background-color: transparent; -fx-text-fill: #6b7280;");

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
            String sql =
                    "SELECT * FROM Reservation WHERE SUBSTRING(DATE, 1, 10) = ? " +
                            "AND (STATUS_OF_ORDER != 'Cancelled' OR STATUS_OF_ORDER IS NULL) " +
                            "ORDER BY DATE ASC";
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

                for (Object[] rowData : rows) {
                    int    id     = (int)    rowData[0];
                    String type   = (String) rowData[1];
                    String name   = (String) rowData[2];
                    String time   = (String) rowData[3];
                    String status = (String) rowData[4];
                    String timeOnly = time != null && time.length() > 10
                            ? time.substring(11) : "";

                    HBox entry = new HBox(8);
                    entry.setStyle(
                            "-fx-background-color: #f9fafb; -fx-padding: 6 8;" +
                                    "-fx-background-radius: 6; -fx-border-color: #e5e7eb;" +
                                    "-fx-border-width: 1; -fx-border-radius: 6;");
                    entry.setAlignment(Pos.CENTER_LEFT);

                    Label typeTag = new Label(type == null ? "?" : type.toUpperCase());
                    String tagBg  = "EVENT".equalsIgnoreCase(type) ? "#000000" : "#22c55e";
                    typeTag.setStyle(
                            "-fx-font-size: 9px; -fx-font-weight: bold; " +
                                    "-fx-background-color: " + tagBg + "; -fx-text-fill: white; " +
                                    "-fx-padding: 2 5; -fx-background-radius: 4;");

                    Label nameLabel = new Label(name);
                    nameLabel.setStyle(
                            "-fx-font-size: 11px; -fx-font-weight: bold; " +
                                    "-fx-text-fill: black;");
                    HBox.setHgrow(nameLabel, Priority.ALWAYS);

                    Label timeLabel2 = new Label(timeOnly);
                    timeLabel2.setStyle("-fx-font-size: 10px; -fx-text-fill: #6b7280;");

                    String statusColor = "Completed".equals(status) ? "#27ae60" : "#e67e00";
                    Label statusLabel  = new Label(
                            status == null || status.isEmpty() ? "Pending" : status);
                    statusLabel.setStyle(
                            "-fx-font-size: 9px; -fx-text-fill: " + statusColor + ";");

                    Button viewInfoBtn = new Button("Info");
                    viewInfoBtn.setStyle(
                            "-fx-font-size: 9px; -fx-background-color: #000000;" +
                                    "-fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 2 6;" +
                                    "-fx-text-fill: white;");
                    viewInfoBtn.setOnAction(e -> showCalendarReservationInfo(id));

                    entry.getChildren().addAll(
                            typeTag, nameLabel, timeLabel2, statusLabel, viewInfoBtn);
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
        if (selectedDateLabel != null)
            selectedDateLabel.setText("Click a highlighted date to view reservations");
    }

    @FXML private void handleNextMonth() {
        currentYearMonth = currentYearMonth.plusMonths(1);
        loadReservationDates();
        if (calendarReservationList != null) calendarReservationList.getChildren().clear();
        if (selectedDateLabel != null)
            selectedDateLabel.setText("Click a highlighted date to view reservations");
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
                            pkgName == null || pkgName.isEmpty()
                                    ? "Package " + pkgNum : pkgName).append("\n");
                    if (!"Food".equals(type))
                        sb.append("Total Guests: ").append(rs.getInt("TOTAL_GUESTS")).append("\n");
                    sb.append("Address     : ").append(rs.getString("ADDRESS")).append("\n");
                    String contact = rs.getString("CONTACT_NUMBER");
                    sb.append("Contact     : ").append(
                            contact == null ? "N/A" : contact).append("\n");
                    String payment = rs.getString("PAYMENT_METHOD");
                    sb.append("Payment     : ").append(
                            payment == null ? "N/A" : payment).append("\n");
                    String status = rs.getString("STATUS_OF_ORDER");
                    sb.append("Status      : ").append(
                            status == null ? "Pending" : status).append("\n");
                    double price = rs.getDouble("PRICE");
                    sb.append("Price       : ").append(
                            price <= 0 ? "Not set"
                                    : "₱" + String.format("%,.2f", price)).append("\n");
                    String payType = rs.getString("PAYMENT_TYPE");
                    sb.append("Pay Type    : ").append(
                            payType == null || payType.isEmpty() ? "Full" : payType).append("\n");
                    sb.append("Amount Paid : ₱").append(
                            String.format("%,.2f", rs.getDouble("AMOUNT_PAID"))).append("\n");
                    double bal = rs.getDouble("BALANCE");
                    sb.append("Balance     : ").append(
                            bal <= 0 ? "None"
                                    : "₱" + String.format("%,.2f", bal)).append("\n");
                    if ("Food".equals(type)) {
                        String customOrder = rs.getString("CUSTOM_ORDER");
                        sb.append("Order       : ").append(
                                customOrder == null ? "N/A" : customOrder).append("\n");
                    }
                    String notes = rs.getString("NOTES");
                    sb.append("Notes       : ").append(
                            notes == null || notes.isEmpty() ? "None" : notes);

                    String finalInfo = sb.toString();
                    javafx.application.Platform.runLater(() -> {
                        Stage infoStage = new Stage();
                        infoStage.initModality(Modality.APPLICATION_MODAL);
                        infoStage.setTitle("Reservation Info");
                        infoStage.setResizable(false);

                        Label infoLabel = new Label(finalInfo);
                        infoLabel.setWrapText(true);
                        infoLabel.setStyle(
                                "-fx-font-family: monospace; -fx-font-size: 13;" +
                                        "-fx-padding: 20;");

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
    // Reservation card (for Reservation Monitor panel)
    // ═════════════════════════════════════════════════════════════════════════

    private VBox createCard(Reservation r) {
        VBox card = new VBox(5);

        String borderLeft;
        String borderColor;

        if ("Event".equalsIgnoreCase(r.type)) {
            borderLeft  = "#000000";
            borderColor = "#9ca3af";
        } else {
            borderLeft  = "#22c55e";
            borderColor = "#bbf7d0";
        }

        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: " + borderColor + " " + borderColor +
                        " " + borderColor + " " + borderLeft + ";" +
                        "-fx-border-width: 1 1 1 3; -fx-padding: 10 10 10 12;" +
                        "-fx-border-radius: 8; -fx-background-radius: 8;");

        String typeText = (r.type == null || r.type.isEmpty()) ? "UNKNOWN" : r.type.toUpperCase();
        String typeBg   = "EVENT".equals(typeText) ? "#000000" : "#22c55e";

        Label typeLabel = new Label(typeText);
        typeLabel.setStyle(
                "-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 6;" +
                        "-fx-background-radius: 4; -fx-background-color: " + typeBg +
                        "; -fx-text-fill: white;");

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
        status.setStyle(
                "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + statusColor + ";");

        String paymentType = (r.paymentType == null || r.paymentType.isEmpty())
                ? "Full" : r.paymentType;
        Label paymentLabel;
        if ("Down".equals(paymentType) && r.balance > 0) {
            paymentLabel = new Label("Balance: ₱" + String.format("%,.2f", r.balance) + " remaining");
            paymentLabel.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #d97706;");
        } else {
            paymentLabel = new Label("Fully Paid");
            paymentLabel.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        }

        HBox buttons = new HBox(8);
        buttons.setPadding(new javafx.geometry.Insets(6, 0, 0, 0));
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn = new Button("Info");
        viewBtn.setStyle(
                "-fx-background-color: #000000; -fx-text-fill: white;" +
                        "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 7 14;" +
                        "-fx-background-radius: 8; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showInfoWindow(r));

        Button completeBtn = new Button("Done");
        completeBtn.setStyle(
                "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 7 14;" +
                        "-fx-background-radius: 8; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: #ef4444; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 7 14;" +
                        "-fx-background-radius: 8; -fx-cursor: hand;");

        if ("Completed".equals(r.status) || "Cancelled".equals(r.status)) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
        }

        completeBtn.setOnAction(e ->
                handleCompleteClick(r, status, paymentLabel, completeBtn, cancelBtn));
        cancelBtn.setOnAction(e ->
                markAsCancelled(r, status, cancelBtn, completeBtn));

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        card.getChildren().addAll(
                typeLabel, name, date, pkg, address, status, paymentLabel, buttons);
        return card;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Reservation complete / cancel (Reservation Monitor panel)
    // ═════════════════════════════════════════════════════════════════════════

    private void handleCompleteClick(Reservation r, Label statusLabel, Label paymentLabel,
                                     Button completeBtn, Button cancelBtn) {
        String paymentType = (r.paymentType == null || r.paymentType.isEmpty())
                ? "Full" : r.paymentType;
        if ("Down".equals(paymentType) && r.balance > 0) {
            Stage payStage = new Stage();
            payStage.initModality(Modality.APPLICATION_MODAL);
            payStage.setTitle("Settle Remaining Balance");
            payStage.setResizable(false);

            Label title = new Label("Settle Remaining Balance");
            title.setStyle(
                    "-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            Label info = new Label(r.name + " remaining balance:\n₱" +
                    String.format("%,.2f", r.balance));
            info.setStyle("-fx-font-size: 13px; -fx-text-fill: #6b7280;");
            info.setWrapText(true);
            Label inputLabel = new Label("Enter Amount Paid (₱)");
            inputLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
            TextField amountField = new TextField();
            amountField.setPromptText("e.g. " + String.format("%.2f", r.balance));
            amountField.setPrefHeight(40);
            amountField.setStyle(
                    "-fx-font-size: 13px; -fx-background-radius: 8;" +
                            "-fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");
            Label errorLabel = new Label("");
            errorLabel.setStyle(
                    "-fx-font-size: 12px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");

            Button confirmBtn = new Button("Confirm & Complete");
            confirmBtn.setPrefHeight(42);
            confirmBtn.setStyle(
                    "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                            "-fx-font-size: 13px; -fx-font-weight: bold;" +
                            "-fx-background-radius: 8; -fx-padding: 8 16;");
            confirmBtn.setOnAction(e -> {
                String text = amountField.getText().trim();
                if (text.isEmpty()) { errorLabel.setText("Please enter an amount."); return; }
                double entered;
                try { entered = Double.parseDouble(text); }
                catch (NumberFormatException ex) {
                    errorLabel.setText("Please enter a valid number."); return;
                }
                if (Math.abs(entered - r.balance) > 0.001) {
                    errorLabel.setText("Amount must exactly match: ₱" +
                            String.format("%,.2f", r.balance));
                    return;
                }
                payStage.close();
                settleBalanceAndComplete(r, statusLabel, paymentLabel, completeBtn, cancelBtn);
            });

            Button cancelPayBtn = new Button("Cancel");
            cancelPayBtn.setPrefHeight(42);
            cancelPayBtn.setStyle(
                    "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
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
            String sql =
                    "UPDATE Reservation SET BALANCE = 0, " +
                            "AMOUNT_PAID = PRICE, PAYMENT_TYPE = 'Full' WHERE ID = ?";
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
                        new Alert(Alert.AlertType.ERROR,
                                "Failed to update payment status.").show());
                return;
            }
            javafx.application.Platform.runLater(() -> {
                paymentLabel.setText("Fully Paid");
                paymentLabel.setStyle(
                        "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
                markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
            });
        }, "POS-SettleBalance");
        t.setDaemon(true);
        t.start();
    }

    private void markAsCompleted(Reservation r, Label statusLabel,
                                 Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            String updateSql =
                    "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed' WHERE ID = ?";
            String insertSql =
                    "INSERT INTO History_Of_Reservation " +
                            "(NAME_OF_CLIENT, TYPE_OF_RESERVATION, DATE, ORDER_PACKAGE, TOTAL_GUESTS, " +
                            "ADDRESS, STATUS_OF_ORDER, PRICE, COMPLETED_DATE) " +
                            "VALUES (?, ?, ?, ?, ?, ?, 'Completed', ?, ?)";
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
                    statusLabel.setStyle(
                            "-fx-font-size: 10px; -fx-font-weight: bold;" +
                                    "-fx-text-fill: #16a34a;");
                    completeBtn.setDisable(true);
                    cancelBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR,
                                "Failed to update reservation.").show());
            }
        }, "POS-CompleteReservation");
        t.setDaemon(true);
        t.start();
    }

    private void markAsCancelled(Reservation r, Label statusLabel,
                                 Button cancelBtn, Button completeBtn) {
        Thread t = new Thread(() -> {
            String sql =
                    "UPDATE Reservation SET STATUS_OF_ORDER = 'Cancelled' WHERE ID = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, r.id);
                ps.executeUpdate();
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("* Cancelled");
                    statusLabel.setStyle(
                            "-fx-font-size: 10px; -fx-font-weight: bold;" +
                                    "-fx-text-fill: #dc2626;");
                    cancelBtn.setDisable(true);
                    completeBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR,
                                "Failed to cancel reservation.").show());
            }
        }, "POS-CancelReservation");
        t.setDaemon(true);
        t.start();
    }

    private void showInfoWindow(Reservation r) {
        Stage infoStage = new Stage();
        infoStage.initModality(Modality.APPLICATION_MODAL);
        infoStage.setTitle("Reservation Info");

        String payType = (r.paymentType == null || r.paymentType.isEmpty())
                ? "Full" : r.paymentType;
        String info =
                "Name        : " + r.name + "\n" +
                        "Type        : " + (r.type == null ? "N/A" : r.type) + "\n" +
                        "Date        : " + r.date + "\n" +
                        "Package     : " + r.orderPackage + "\n" +
                        "Total Guests: " + r.totalGuests + "\n" +
                        "Address     : " + r.address + "\n" +
                        "Status      : " + (r.status == null || r.status.isEmpty()
                        ? "Pending" : r.status) + "\n" +
                        "Price       : " + (r.price <= 0 ? "Not set"
                        : "₱" + String.format("%,.2f", r.price)) + "\n" +
                        "Pay Type    : " + payType + "\n" +
                        "Amount Paid : ₱" + String.format("%,.2f", r.amountPaid) + "\n" +
                        "Balance     : " + (r.balance <= 0 ? "None"
                        : "₱" + String.format("%,.2f", r.balance));

        Label infoLabel = new Label(info);
        infoLabel.setStyle(
                "-fx-font-family: monospace; -fx-font-size: 13; -fx-padding: 20;");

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