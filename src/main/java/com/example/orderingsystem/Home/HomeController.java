package com.example.orderingsystem.Home;

import com.example.orderingsystem.Auth.SessionManager;
import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Cache.ViewManager;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Management.ManagementController;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Order.OrderDAO;
import com.example.orderingsystem.Order.OrderDetail;
import com.example.orderingsystem.Reservation.ReservationDAO;
import com.example.orderingsystem.concurrent.BackgroundRefreshService;
import com.example.orderingsystem.HelloApplication;
import com.example.orderingsystem.realtime.SupabaseRealtimeService;
import javafx.collections.ListChangeListener;
import javafx.scene.image.Image;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.VBox;
import javafx.scene.layout.TilePane;

import java.net.URL;
import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class HomeController implements MainController.Refreshable {

    @FXML private VBox      reservationList;
    @FXML private TextField reservationSearchField;
    @FXML private VBox      orderMonitorList;
    @FXML private Label     ordersCountLabel;
    @FXML private Label     reservationsCountLabel;
    @FXML private GridPane  calendarGrid;
    @FXML private Label     monthYearLabel;
    @FXML private Label     selectedDateLabel;
    @FXML private VBox      calendarReservationList;

    private YearMonth currentYearMonth = YearMonth.now();
    private Map<String, Set<String>> reservationDateTypes = new HashMap<>();
    String version = HelloApplication.CURRENT_VERSION;

    private ScheduledExecutorService reservationRefreshScheduler;
    private ScheduledExecutorService calendarRefreshScheduler;
    private final AtomicBoolean reservationInFlight = new AtomicBoolean(false);
    private final AtomicBoolean calendarInFlight    = new AtomicBoolean(false);
    private final Set<Integer> openReservationEditIds = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Set<String> editingCardKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<String, VBox> cardCache = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void refresh() {
        rebuildOrderMonitor();
        loadReservations();
        updateStats();
        loadReservationDates();
    }

    // ═══════════════════════════════════════════════════════════════
    // Initialize
    // ═══════════════════════════════════════════════════════════════

    @FXML
    public void initialize() {
        AppCache.getInstance().getActiveOrders().addListener(
                (ListChangeListener<Order>) change -> rebuildOrderMonitor());
        rebuildOrderMonitor();

        loadReservations();
        startReservationAutoRefresh();

        updateStats();

        loadReservationDates();
        buildCalendar();
        startCalendarAutoRefresh();

        if (reservationSearchField != null) {
            reservationSearchField.textProperty().addListener(
                    (obs, oldVal, newVal) -> filterReservations(newVal.trim()));
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // Auto-refresh schedulers
    // ═══════════════════════════════════════════════════════════════

    private void startReservationAutoRefresh() {
        if (reservationRefreshScheduler != null && !reservationRefreshScheduler.isShutdown()) return;
        reservationRefreshScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "POS-ReservationMonitorRefresh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        reservationRefreshScheduler.scheduleAtFixedRate(() -> {
            if (!openReservationEditIds.isEmpty()) {
                System.out.println("[ReservationRefresh] Edit in progress — skipping refresh.");
                return;
            }
            if (reservationInFlight.compareAndSet(false, true)) {
                try {
                    String kw = getCurrentSearchKeyword();
                    List<Reservation> fresh = getActiveReservations();
                    if (kw != null && !kw.isEmpty()) {
                        final String lower = kw.toLowerCase();
                        fresh.removeIf(r -> r.name == null || !r.name.toLowerCase().contains(lower));
                    }
                    javafx.application.Platform.runLater(() -> rebuildReservationList(fresh));
                } catch (Exception e) {
                    System.err.println("[ReservationRefresh] " + e.getMessage());
                } finally {
                    reservationInFlight.set(false);
                }
            }
        }, 10, 10, TimeUnit.SECONDS);
    }

    private void startCalendarAutoRefresh() {
        if (calendarRefreshScheduler != null && !calendarRefreshScheduler.isShutdown()) return;
        calendarRefreshScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "POS-CalendarAutoRefresh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        calendarRefreshScheduler.scheduleAtFixedRate(() -> {
            if (calendarInFlight.compareAndSet(false, true)) {
                try {
                    Map<String, Set<String>> types = fetchReservationDateTypesFromDb();
                    javafx.application.Platform.runLater(() -> {
                        reservationDateTypes = types;
                        buildCalendar();
                    });
                } catch (Exception e) {
                    System.err.println("[CalendarRefresh] " + e.getMessage());
                } finally {
                    calendarInFlight.set(false);
                }
            }
        }, 30, 30, TimeUnit.SECONDS);
    }

    public void stopAutoRefresh() {
        shutdownScheduler(reservationRefreshScheduler, "ReservationMonitor");
        shutdownScheduler(calendarRefreshScheduler, "Calendar");
    }

    private void shutdownScheduler(ScheduledExecutorService svc, String name) {
        if (svc == null || svc.isShutdown()) return;
        svc.shutdown();
        try {
            if (!svc.awaitTermination(2, TimeUnit.SECONDS)) svc.shutdownNow();
        } catch (InterruptedException e) {
            svc.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // LOGOUT
    // ═══════════════════════════════════════════════════════════════

    @FXML
    private void handleLogout() {
        stopAutoRefresh();
        if (ViewManager.getInstance().isCached(ViewManager.MANAGEMENT)) {
            ViewManager.CachedView mgmtView = ViewManager.getInstance().getView(ViewManager.MANAGEMENT);
            if (mgmtView != null && mgmtView.controller instanceof ManagementController mc) {
                mc.stopSalesAutoRefresh();
            }
        }
        BackgroundRefreshService.getInstance().stop();
        SupabaseRealtimeService.getInstance().disconnect();
        AppCache.getInstance().clearAll();
        ViewManager.getInstance().clearAll();
        SessionManager.getInstance().clear();

        javafx.application.Platform.runLater(() -> {
            try {
                URL url = HomeController.class.getResource(
                        "/com/example/orderingsystem/Auth/Login.fxml");
                if (url == null) {
                    new Alert(Alert.AlertType.ERROR, "Cannot find Login.fxml").show();
                    return;
                }
                FXMLLoader loader = new FXMLLoader(url);
                Parent root = loader.load();
                Stage stage = (Stage) orderMonitorList.getScene().getWindow();
                stage.setScene(new Scene(root, 640, 640));
                stage.setTitle("Zeny's Cuisine " + "Version: " + version);
                stage.setMaximized(false);

                Image logoIcon = new Image(getClass().getResourceAsStream("/com/example/orderingsystem/Zeny's & Kids Cuisine Image/ZenyKidsCuisine.png"));
                stage.getIcons().add(logoIcon);

                stage.centerOnScreen();
                stage.show();
            } catch (Exception e) {
                e.printStackTrace();
                new Alert(Alert.AlertType.ERROR, "Logout failed: " + e.getMessage()).show();
            }
        });
    }

    // ═══════════════════════════════════════════════════════════════
    // Orders Monitor
    // ═══════════════════════════════════════════════════════════════

    private void rebuildOrderMonitor() {
        if (orderMonitorList == null) return;
        Thread t = new Thread(() -> {
            List<Reservation> todayReservations = getTodayReservations();
            javafx.application.Platform.runLater(() -> {
                orderMonitorList.getChildren().clear();

                List<Order> orders = new ArrayList<>(AppCache.getInstance().getActiveOrders());
                orders.removeIf(o -> "Completed".equals(o.getStatus()) || "Cancelled".equals(o.getStatus()));

                List<Reservation> todayEvents = new ArrayList<>();
                List<Reservation> todayFood   = new ArrayList<>();
                for (Reservation r : todayReservations) {
                    if ("Food".equalsIgnoreCase(r.type == null ? "" : r.type.trim())) todayFood.add(r);
                    else todayEvents.add(r);
                }

                boolean hasContent = false;
                Set<String> liveKeys = new HashSet<>();

                if (!todayEvents.isEmpty()) {
                    HBox hdr = makeSectionHeader("📅  TODAY'S EVENT RESERVATIONS  —  PRIORITY", "#1d4ed8");
                    orderMonitorList.getChildren().add(hdr);

                    VBox eventGrid = new VBox(10);
                    List<VBox> eventCards = new ArrayList<>();
                    for (Reservation r : todayEvents) {
                        String key = "event-" + r.id;
                        liveKeys.add(key);
                        VBox node = (editingCardKeys.contains(key) && cardCache.containsKey(key))
                                ? cardCache.get(key)
                                : createEventReservationOrderCard(r);
                        cardCache.put(key, node);
                        eventCards.add(node);
                    }
                    for (int i = 0; i < eventCards.size(); i += 2) {
                        HBox row = new HBox(10);
                        row.setFillHeight(false);
                        row.setAlignment(Pos.TOP_LEFT);
                        row.getChildren().add(eventCards.get(i));
                        if (i + 1 < eventCards.size()) row.getChildren().add(eventCards.get(i + 1));
                        eventGrid.getChildren().add(row);
                    }
                    orderMonitorList.getChildren().add(eventGrid);
                    hasContent = true;
                }

                if (!todayFood.isEmpty()) {
                    HBox hdr = makeSectionHeader("🍽  TODAY'S FOOD RESERVATIONS  —  PRIORITY", "#22c55e");
                    orderMonitorList.getChildren().add(hdr);

                    VBox foodGrid = new VBox(10);
                    List<VBox> foodCards = new ArrayList<>();
                    for (Reservation r : todayFood) {
                        String key = "food-" + r.id;
                        liveKeys.add(key);
                        VBox node = (editingCardKeys.contains(key) && cardCache.containsKey(key))
                                ? cardCache.get(key)
                                : createFoodReservationOrderCard(r);
                        cardCache.put(key, node);
                        foodCards.add(node);
                    }
                    for (int i = 0; i < foodCards.size(); i += 2) {
                        HBox row = new HBox(10);
                        row.setFillHeight(false);       // <-- key line: don't stretch children to match row height
                        row.setAlignment(Pos.TOP_LEFT);
                        row.getChildren().add(foodCards.get(i));
                        if (i + 1 < foodCards.size()) row.getChildren().add(foodCards.get(i + 1));
                        foodGrid.getChildren().add(row);
                    }
                    orderMonitorList.getChildren().add(foodGrid);
                    hasContent = true;
                }

                if (!orders.isEmpty()) {
                    if (hasContent) {
                        HBox hdr2 = makeSectionHeader("🛒  REGULAR ORDERS TODAY", "#000000");
                        orderMonitorList.getChildren().add(hdr2);
                    }
                    List<Order> fifo = new ArrayList<>(orders);
                    Collections.reverse(fifo);

                    VBox orderGrid = new VBox(10);
                    List<VBox> orderCards = new ArrayList<>();
                    for (Order o : fifo) {
                        String key = "order-" + o.getId();
                        liveKeys.add(key);
                        VBox node = (editingCardKeys.contains(key) && cardCache.containsKey(key))
                                ? cardCache.get(key)
                                : createOrderCard(o);
                        cardCache.put(key, node);
                        orderCards.add(node);
                    }
                    for (int i = 0; i < orderCards.size(); i += 2) {
                        HBox row = new HBox(10);
                        row.setFillHeight(false);       // <-- key line
                        row.setAlignment(Pos.TOP_LEFT);
                        row.getChildren().add(orderCards.get(i));
                        if (i + 1 < orderCards.size()) row.getChildren().add(orderCards.get(i + 1));
                        orderGrid.getChildren().add(row);
                    }
                    orderMonitorList.getChildren().add(orderGrid);
                    hasContent = true;
                }
                // Drop cache entries for cards that no longer exist (completed,
                // cancelled, or otherwise removed) so the cache doesn't grow forever.
                cardCache.keySet().retainAll(liveKeys);

                if (!hasContent) {
                    Label empty = new Label("No active orders or reservations today.");
                    empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
                    orderMonitorList.getChildren().add(empty);
                }
                updateStats();
            });
        }, "POS-RebuildOrderMonitor");
        t.setDaemon(true);
        t.start();
    }

    private HBox makeSectionHeader(String text, String bgColor) {
        HBox hdr = new HBox();
        hdr.setAlignment(Pos.CENTER_LEFT);
        hdr.setStyle("-fx-background-color: " + bgColor +
                "; -fx-background-radius: 8; -fx-padding: 6 12;");
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: white;");
        hdr.getChildren().add(lbl);
        return hdr;
    }

    // ═══════════════════════════════════════════════════════════════
    // Today's reservations (both Food and Event)
    // ═══════════════════════════════════════════════════════════════

    private List<Reservation> getTodayReservations() {
        List<Reservation> list = new ArrayList<>();
        String today = LocalDate.now().toString();
        String sql =
                "SELECT * FROM Reservation " +
                        "WHERE SUBSTRING(TRIM(COALESCE(DATE, '')), 1, 10) = ? " +
                        "AND (STATUS_OF_ORDER IS NULL OR TRIM(STATUS_OF_ORDER) = '' " +
                        "     OR (UPPER(TRIM(STATUS_OF_ORDER)) <> 'COMPLETED' AND UPPER(TRIM(STATUS_OF_ORDER)) <> 'CANCELLED')) " +
                        "ORDER BY DATE ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, today);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapReservation(rs));
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    private static boolean isValidReservationDatePrefix(String rawDate) {
        if (rawDate == null) return false;
        String trimmed = rawDate.trim();
        if (trimmed.length() < 10) return false;
        try {
            LocalDate.parse(trimmed.substring(0, 10));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // Stats
    // ═══════════════════════════════════════════════════════════════

    private void updateStats() {
        long todayOrders = AppCache.getInstance().getActiveOrders().stream()
                .filter(o -> o.getOrderDate().toLocalDate().equals(LocalDate.now()))
                .filter(o -> !"Completed".equals(o.getStatus()) && !"Cancelled".equals(o.getStatus()))
                .count();
        if (ordersCountLabel != null) ordersCountLabel.setText(String.valueOf(todayOrders));

        Thread t = new Thread(() -> {
            String today = LocalDate.now().toString();
            String sql =
                    "SELECT COUNT(*) FROM Reservation " +
                            "WHERE (STATUS_OF_ORDER IS NULL OR TRIM(STATUS_OF_ORDER) = '' " +
                            "       OR (UPPER(TRIM(STATUS_OF_ORDER)) <> 'COMPLETED' AND UPPER(TRIM(STATUS_OF_ORDER)) <> 'CANCELLED')) " +
                            "AND SUBSTRING(TRIM(COALESCE(DATE, '')), 1, 10) <> ?";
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
            } catch (SQLException e) { e.printStackTrace(); }
        }, "POS-StatsQuery");
        t.setDaemon(true);
        t.start();
    }

    // ═══════════════════════════════════════════════════════════════
    // Regular order card — FIXED deliver button + all info shown
    // ═══════════════════════════════════════════════════════════════

    private VBox createOrderCard(Order o) {
        VBox card = new VBox(6);
        card.setPrefWidth(525);
        String borderColor = "Completed".equals(o.getStatus()) ? "#96F3B6"
                : "Cancelled".equals(o.getStatus()) ? "#FECACA" : "#000000";
        card.setStyle(
                "-fx-background-color: #ffffff; -fx-border-color: " + borderColor + ";" +
                        "-fx-border-width: 4; -fx-padding: 12;" +
                        "-fx-border-radius: 10; -fx-background-radius: 10;");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

        // ── Header row ────────────────────────────────────────────────────────────
        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label orderIdLabel = new Label("Order #" + o.getId());
        orderIdLabel.setStyle("-fx-text-fill: black; -fx-font-weight: bold; -fx-font-size: 13;");
        HBox.setHgrow(orderIdLabel, Priority.ALWAYS);
        Label statusChip = buildStatusChip(o.getStatus() == null ? "Pending" : o.getStatus());
        headerRow.getChildren().addAll(orderIdLabel, statusChip);

        // ── Customer ──────────────────────────────────────────────────────────────
        String customer = (o.getCustomerName() == null || o.getCustomerName().isBlank())
                ? "Unknown" : o.getCustomerName();
        Label customerLabel = new Label("👤  " + customer);
        customerLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #374151;");

        // ── Date ──────────────────────────────────────────────────────────────────
        Label dateLabel = new Label("🕐  " + o.getOrderDate().format(fmt));
        dateLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        // ── Total ─────────────────────────────────────────────────────────────────
        Label totalLabel = new Label(String.format("💰  Total: ₱%.2f", o.getTotalAmount()));
        totalLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        // ── Payment ───────────────────────────────────────────────────────────────
        String pm = (o.getPaymentMethod() == null || o.getPaymentMethod().isBlank())
                ? "Cash" : o.getPaymentMethod();
        String pmColor = "GCash".equalsIgnoreCase(pm) ? "#4a6cf7" : "#374151";
        String pmIcon  = "GCash".equalsIgnoreCase(pm) ? "📱" : "💵";
        Label paymentLabel = new Label(pmIcon + "  Payment: " + pm);
        paymentLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + pmColor +
                "; -fx-font-weight: bold;");

        card.getChildren().addAll(headerRow, customerLabel, dateLabel, totalLabel, paymentLabel);

        // ── Cash details ──────────────────────────────────────────────────────────
        if ("Cash".equalsIgnoreCase(pm)) {
            if (o.getAmountReceived() > 0) {
                Label receivedLabel = new Label(String.format("💵  Received: ₱%.2f  |  Change: ₱%.2f",
                        o.getAmountReceived(), o.getChangeAmount()));
                receivedLabel.setStyle("-fx-font-size: 10; -fx-text-fill: #6b7280;");
                card.getChildren().add(receivedLabel);
            }
        }

        // ── GCash ref ─────────────────────────────────────────────────────────────
        if ("GCash".equalsIgnoreCase(pm) &&
                o.getGcashReference() != null && !o.getGcashReference().isBlank()) {
            Label gcashRef = new Label("🔖  Ref: " + o.getGcashReference());
            gcashRef.setStyle("-fx-font-size: 10; -fx-text-fill: #6b7280;");
            card.getChildren().add(gcashRef);
        }

        // ── Phone ─────────────────────────────────────────────────────────────────
        String phoneDisplay = (o.getPhoneNumber() == null || o.getPhoneNumber().isBlank())
                ? "N/A" : o.getPhoneNumber();
        Label phoneLabel = new Label("📞  " + phoneDisplay);
        phoneLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #374151;");
        card.getChildren().add(phoneLabel);

// ── Location ──────────────────────────────────────────────────────────────
        String locationDisplay = (o.getLocation() == null || o.getLocation().isBlank())
                ? "N/A" : o.getLocation();
        Label locLabel = new Label("📍  " + locationDisplay);
        locLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #374151;");
        locLabel.setWrapText(true);
        card.getChildren().add(locLabel);

// ── Delivery time ─────────────────────────────────────────────────────────
        String deliveryDisplay = (o.getDeliveryTime() == null || o.getDeliveryTime().isBlank())
                ? "N/A" : o.getDeliveryTime();
        Label timeLabel = new Label("⏰  Deliver at: " + deliveryDisplay);
        timeLabel.setStyle("-fx-font-size: 11; -fx-font-weight: bold; -fx-text-fill: #7c3aed;");
        card.getChildren().add(timeLabel);

// ── Notes ─────────────────────────────────────────────────────────────────
        String notesDisplay = (o.getNotes() == null || o.getNotes().isBlank())
                ? "None" : o.getNotes();
        Label notesLabel = new Label("📝  " + notesDisplay);
        notesLabel.setStyle(
                "-fx-font-size: 11; -fx-text-fill: #6b7280; -fx-font-style: italic;");
        notesLabel.setWrapText(true);
        card.getChildren().add(notesLabel);

        // ── Delivered badge ───────────────────────────────────────────────────────
        boolean alreadyDelivered = o.isDelivered();
        Label deliveredBadge = new Label(alreadyDelivered ? "✅  Delivered" : "🚚  Not yet delivered");
        deliveredBadge.setStyle(alreadyDelivered
                ? "-fx-font-size: 11; -fx-font-weight: bold; -fx-text-fill: #16a34a;"
                : "-fx-font-size: 11; -fx-font-weight: bold; -fx-text-fill: #d97706;");
        card.getChildren().add(deliveredBadge);

        // ── Inline edit panel ────────────────────────────────────────────────────
        VBox editPane = new VBox(6);
        editPane.setVisible(false);
        editPane.setManaged(false);
        editPane.setStyle("-fx-padding: 8 0 0 0;");

        TextField nameField     = editField(customer, "Customer name");
        TextField phoneField    = editField(o.getPhoneNumber() != null ? o.getPhoneNumber() : "", "Phone number");
        TextField locationField = editField(o.getLocation() != null ? o.getLocation() : "", "Delivery address");
        TextField deliveryField = editField(o.getDeliveryTime() != null ? o.getDeliveryTime() : "", "Deliver at (e.g. 6:00 PM)");
        TextField notesField    = editField(o.getNotes() != null ? o.getNotes() : "", "Notes");

        ComboBox<String> statusCombo = new ComboBox<>();
        statusCombo.getItems().addAll("Pending", "Completed", "Cancelled");
        statusCombo.setValue((o.getStatus() == null || o.getStatus().isEmpty()) ? "Pending" : o.getStatus());
        statusCombo.setStyle("-fx-font-size: 12px; -fx-background-radius: 6;");
        statusCombo.setPrefWidth(200);

        Label editStatusMsg = new Label("");
        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

        Button editBtn = new Button("Edit");
        styleBtn(editBtn, "#4a6cf7");

        Button saveBtn = new Button("💾  Save Changes");
        saveBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px;" +
                "-fx-background-radius: 8; -fx-padding: 6 14; -fx-cursor: hand;");

        saveBtn.setOnAction(ev -> {
            String newName     = nameField.getText().trim();
            String newPhone     = phoneField.getText().trim();
            String newLocation  = locationField.getText().trim();
            String newDelivery  = deliveryField.getText().trim();
            String newNotes     = notesField.getText().trim();
            String newStatus    = statusCombo.getValue();
            String oldStatus    = o.getStatus();

            if (newName.isEmpty()) {
                editStatusMsg.setText("Customer name is required.");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }

            // Same guard as the dedicated Complete button — can't complete an
            // order via the edit panel unless it's already been delivered.
            if ("Completed".equals(newStatus) && !o.isDelivered()) {
                editStatusMsg.setText("Mark as Delivered before setting status to Completed.");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }

            final String fn = newName, fp = newPhone, floc = newLocation;
            final String fd = newDelivery, fnotes = newNotes, fs = newStatus;

            Thread bg = new Thread(() -> {
                boolean ok = OrderDAO.updateOrderInfo(o.getId(), fn, fp, floc, fd, fnotes, fs);

                boolean shouldDeduct = ok
                        && "Completed".equals(fs)
                        && !"Completed".equals(oldStatus);

                List<String> lowStock = new ArrayList<>();
                if (shouldDeduct) {
                    OrderDAO.deductInventoryByOrderId(o.getId());
                    OrderDAO.deductPackagingByOrderId(o.getId());
                    lowStock = OrderDAO.getLowStockWarningsByOrderId(o.getId());
                    BackgroundRefreshService.getInstance().forceRefreshInventory();
                }

                final boolean success  = ok;
                final boolean deducted = shouldDeduct;
                final List<String> ls  = lowStock;

                javafx.application.Platform.runLater(() -> {
                    if (success) {
                        o.setCustomerName(fn);
                        o.setPhoneNumber(fp);
                        o.setLocation(floc);
                        o.setDeliveryTime(fd);
                        o.setNotes(fnotes);
                        o.setStatus(fs);

                        customerLabel.setText("👤  " + fn);
                        phoneLabel.setText("📞  " + (fp.isEmpty() ? "N/A" : fp));
                        locLabel.setText("📍  " + (floc.isEmpty() ? "N/A" : floc));
                        timeLabel.setText("⏰  Deliver at: " + (fd.isEmpty() ? "N/A" : fd));
                        notesLabel.setText("📝  " + (fnotes.isEmpty() ? "None" : fnotes));
                        updateChip(statusChip, fs);

                        if (deducted) {
                            AppCache.getInstance().removeOrderFromCache(o.getId());
                        }

                        editStatusMsg.setText("✅ Saved successfully!");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

                        new Thread(() -> {
                            try { Thread.sleep(1200); } catch (InterruptedException ignored) {}
                            javafx.application.Platform.runLater(() -> {
                                editPane.setVisible(false);
                                editPane.setManaged(false);
                                editStatusMsg.setText("");
                                editBtn.setText("Edit");
                                editingCardKeys.remove("order-" + o.getId());
                                cardCache.remove("order-" + o.getId());
                                rebuildOrderMonitor();
                            });
                        }).start();

                        updateStats();

                        if (deducted && !ls.isEmpty()) {
                            showLowStockAlert(ls);
                        }
                    } else {
                        editStatusMsg.setText("❌ Save failed. Please try again.");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                    }
                });
            }, "POS-SaveOrderFromMonitor");
            bg.setDaemon(true);
            bg.start();
        });

        editPane.getChildren().addAll(
                editRow("Customer", nameField),
                editRow("Phone",    phoneField),
                editRow("Address",  locationField),
                editRow("Deliver at", deliveryField),
                editRow("Notes",    notesField),
                editRow("Status",   statusCombo),
                editStatusMsg,
                saveBtn
        );
        card.getChildren().add(editPane);

        // ── Buttons ───────────────────────────────────────────────────────────────
        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn     = new Button("View Items");
        Button deliverBtn  = new Button(alreadyDelivered ? "✅ Delivered" : "🚚 Deliver");
        Button completeBtn = new Button("Complete");
        Button cancelBtn   = new Button("Cancel");

        styleBtn(viewBtn, "#000000");
        styleBtn(editBtn, "#4a6cf7");
        styleBtn(deliverBtn, alreadyDelivered ? "#16a34a" : "#f59e0b");
        styleBtn(completeBtn, "green");
        styleBtn(cancelBtn, "red");

        boolean isDone = "Completed".equals(o.getStatus()) || "Cancelled".equals(o.getStatus());

        if (isDone) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            deliverBtn.setDisable(true);
            editBtn.setDisable(true);
        } else {
            if (!alreadyDelivered) {
                completeBtn.setDisable(true);
                completeBtn.setTooltip(new Tooltip("Mark as Delivered first before completing."));
            }
            if (alreadyDelivered) {
                deliverBtn.setDisable(true);
            }
        }

        viewBtn.setOnAction(e -> showOrderItemsWindow(o));

        editBtn.setOnAction(e -> {
            boolean opening = !editPane.isVisible();
            editPane.setVisible(opening);
            editPane.setManaged(opening);
            editBtn.setText(opening ? "✕ Close Edit" : "Edit");
            String cardKey = "order-" + o.getId();
            if (opening) editingCardKeys.add(cardKey); else editingCardKeys.remove(cardKey);
        });

        deliverBtn.setOnAction(e -> {
            if (o.isDelivered()) return;
            OrderDAO.markDelivered(o.getId());
            o.setDelivered(true);
            AppCache.getInstance().updateOrderDeliveredInCache(o.getId(), true);
            deliveredBadge.setText("✅  Delivered");
            deliveredBadge.setStyle(
                    "-fx-font-size: 11; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
            styleBtn(deliverBtn, "#16a34a");
            deliverBtn.setText("✅ Delivered");
            deliverBtn.setDisable(true);
            completeBtn.setDisable(false);
            completeBtn.setTooltip(null);
        });

        completeBtn.setOnAction(e -> {
            if (!o.isDelivered()) {
                new Alert(Alert.AlertType.WARNING,
                        "Please mark the order as Delivered before completing it.").show();
                return;
            }
            OrderDAO.updateOrderStatus(o.getId(), "Completed");
            OrderDAO.deductInventoryByOrderId(o.getId());
            OrderDAO.deductPackagingByOrderId(o.getId());
            AppCache.getInstance().removeOrderFromCache(o.getId());
            BackgroundRefreshService.getInstance().forceRefreshInventory();
            updateStats();
        });

        cancelBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Cancelled");
            AppCache.getInstance().removeOrderFromCache(o.getId());
            updateStats();
        });

        buttons.getChildren().addAll(viewBtn, editBtn, deliverBtn, completeBtn, cancelBtn);
        card.getChildren().add(buttons);
        return card;
    }

    // ═══════════════════════════════════════════════════════════════
    // Food reservation priority card (Orders Monitor)
    // ═══════════════════════════════════════════════════════════════

    private VBox createFoodReservationOrderCard(Reservation r) {
        VBox card = new VBox(6);
        card.setPrefWidth(525);
        boolean isDone = "Completed".equals(r.status) || "Cancelled".equals(r.status);
        String borderColor = isDone
                ? ("Completed".equals(r.status) ? "#96F3B6" : "#FECACA") : "#22c55e";
        card.setStyle(
                "-fx-background-color: #f0fdf4; -fx-border-color: " + borderColor + ";" +
                        "-fx-border-width: 4; -fx-padding: 12;" +
                        "-fx-border-radius: 10; -fx-background-radius: 10;");

        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label badge = new Label("⭐ FOOD RESERVE");
        badge.setStyle("-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 7;" +
                "-fx-background-radius: 20; -fx-background-color: #22c55e; -fx-text-fill: white;");
        Label nameLabel = new Label(r.name == null ? "Unknown" : r.name);
        nameLabel.setStyle("-fx-font-size: 13; -fx-font-weight: bold; -fx-text-fill: black;");
        HBox.setHgrow(nameLabel, Priority.ALWAYS);
        Label statusChip = buildStatusChip(
                (r.status == null || r.status.isBlank()) ? "Pending" : r.status);
        headerRow.getChildren().addAll(badge, nameLabel, statusChip);

        String timeOnly = (r.date != null && r.date.length() > 10) ? r.date.substring(11) : "";
        Label timeLabel = new Label("🕐  " + (timeOnly.isBlank() ? "No time set" : timeOnly));
        timeLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label totalLabel = new Label(String.format("💰  Total: ₱%,.2f", r.price));
        totalLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        String payType = (r.paymentType == null || r.paymentType.isBlank()) ? "Full" : r.paymentType;
        Label payLabel;
        if ("Down".equals(payType) && r.balance > 0) {
            payLabel = new Label("⚠️  Down  |  Balance: ₱" + String.format("%,.2f", r.balance));
            payLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #d97706; -fx-font-weight: bold;");
        } else {
            payLabel = new Label("✅  Fully Paid");
            payLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #16a34a; -fx-font-weight: bold;");
        }

        card.getChildren().addAll(headerRow, timeLabel);

        Label contactDisp = new Label();
        if (r.contact != null && !r.contact.isBlank()) {
            contactDisp.setText("📞  " + r.contact);
            contactDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
            card.getChildren().add(contactDisp);
        }
        Label addressDisp = new Label();
        if (r.address != null && !r.address.isBlank()) {
            addressDisp.setText("📍  " + r.address);
            addressDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
            addressDisp.setWrapText(true);
            card.getChildren().add(addressDisp);
        }

        card.getChildren().addAll(totalLabel, payLabel);

        if (r.customOrder != null && !r.customOrder.isBlank()) {
            Label ol = new Label("📋  " + r.customOrder.replace("\n", ", "));
            ol.setStyle("-fx-font-size: 10; -fx-text-fill: #374151; -fx-font-style: italic;");
            ol.setWrapText(true);
            card.getChildren().add(ol);
        }
        Label notesDisp = new Label();
        if (r.notes != null && !r.notes.isBlank()) {
            notesDisp.setText("📝  " + r.notes);
            notesDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280; -fx-font-style: italic;");
            notesDisp.setWrapText(true);
            card.getChildren().add(notesDisp);
        }

        // ── Inline edit panel ────────────────────────────────────────────────
        VBox editPane = new VBox(6);
        editPane.setVisible(false);
        editPane.setManaged(false);
        editPane.setStyle("-fx-padding: 8 0 0 0;");

        TextField nameField    = editField(r.name, "Client name");
        TextField dateField    = editField(r.date, "Date (yyyy-MM-dd HH:mm AM/PM)");
        TextField addrField    = editField(r.address, "Address");
        TextField contactField = editField(r.contact != null ? r.contact : "", "Contact number");
        TextField notesField   = editField(r.notes != null ? r.notes : "", "Notes");

        ComboBox<String> statusCombo = new ComboBox<>();
        statusCombo.getItems().addAll("Pending", "Confirmed", "Completed", "Cancelled");
        statusCombo.setValue((r.status == null || r.status.isEmpty()) ? "Pending" : r.status);
        statusCombo.setStyle("-fx-font-size: 12px; -fx-background-radius: 6;");
        statusCombo.setPrefWidth(200);

        Label editStatusMsg = new Label("");
        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

        Button editBtn = new Button("Edit");
        styleBtn(editBtn, "#4a6cf7");

        Button saveBtn = new Button("💾  Save Changes");
        saveBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px;" +
                "-fx-background-radius: 8; -fx-padding: 6 14; -fx-cursor: hand;");

        saveBtn.setOnAction(ev -> {
            String newName    = nameField.getText().trim();
            String newDate    = dateField.getText().trim();
            String newAddr    = addrField.getText().trim();
            String newStatus  = statusCombo.getValue();
            String newContact = contactField.getText().trim();
            String newNotes   = notesField.getText().trim();

            if (newName.isEmpty() || newDate.isEmpty() || newAddr.isEmpty()) {
                editStatusMsg.setText("Name, date and address are required.");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }
            if (!isValidReservationDatePrefix(newDate)) {
                editStatusMsg.setText("Date must start with yyyy-MM-dd (e.g. 2026-12-06 10:00 AM).");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }

            final String fn = newName, fd = newDate, fa = newAddr;
            final String fs = newStatus, fc = newContact, fnotes = newNotes;
            final String oldStatus = r.status;

            Thread bg = new Thread(() -> {
                String completedDate = null;
                if ("Completed".equals(fs) || "Cancelled".equals(fs)) {
                    completedDate = LocalDate.now().toString();
                }
                final String fcd = completedDate;

                String sql =
                        "UPDATE Reservation SET NAME_OF_CLIENT=?, DATE=?, ADDRESS=?, " +
                                "STATUS_OF_ORDER=?, CONTACT_NUMBER=?, NOTES=?, " +
                                "COMPLETED_DATE=? WHERE ID=?";
                boolean ok = false;
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, fn); ps.setString(2, fd); ps.setString(3, fa);
                    ps.setString(4, fs);
                    ps.setString(5, fc.isEmpty() ? null : fc);
                    ps.setString(6, fnotes.isEmpty() ? null : fnotes);
                    ps.setString(7, fcd);
                    ps.setInt(8, r.id);
                    ps.executeUpdate();
                    ok = true;
                } catch (SQLException ex) { ex.printStackTrace(); }

                List<String> lowStock = new ArrayList<>();
                boolean shouldDeduct = ok
                        && "Completed".equals(fs)
                        && !"Completed".equals(oldStatus);

                if (shouldDeduct) {
                    ReservationDAO.deductInventoryByReservationId(r.id);
                    ReservationDAO.deductPackagingByReservationId(r.id);
                    lowStock = ReservationDAO.getLowStockWarningsByReservationId(r.id);
                    BackgroundRefreshService.getInstance().forceRefreshInventory();
                }

                final boolean success  = ok;
                final List<String> ls  = lowStock;
                final boolean deducted = shouldDeduct;

                javafx.application.Platform.runLater(() -> {
                    if (success) {
                        r.name = fn; r.date = fd; r.address = fa;
                        r.status = fs; r.contact = fc; r.notes = fnotes;
                        if (fcd != null) r.completedDate = fcd;

                        nameLabel.setText(r.name);
                        timeLabel.setText("🕐  " + ((r.date != null && r.date.length() > 10)
                                ? r.date.substring(11) : "No time set"));
                        contactDisp.setText("📞  " + r.contact);
                        addressDisp.setText("📍  " + r.address);
                        if (r.notes != null && !r.notes.isBlank()) {
                            notesDisp.setText("📝  " + r.notes);
                        }
                        updateChip(statusChip, fs);

                        editStatusMsg.setText("✅ Saved successfully!");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

                        new Thread(() -> {
                            try { Thread.sleep(1200); } catch (InterruptedException ignored) {}
                            javafx.application.Platform.runLater(() -> {
                                editPane.setVisible(false);
                                editPane.setManaged(false);
                                editStatusMsg.setText("");
                                editBtn.setText("Edit");
                                editingCardKeys.remove("food-" + r.id);
                                cardCache.remove("food-" + r.id);
                                rebuildOrderMonitor();
                                loadReservations();
                            });
                        }).start();

                        updateStats();
                        loadReservationDates();

                        if (deducted && !ls.isEmpty()) {
                            showLowStockAlert(ls);
                        }
                    } else {
                        editStatusMsg.setText("❌ Save failed. Please try again.");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                    }
                });
            }, "POS-SaveFoodReserveFromMonitor");
            bg.setDaemon(true);
            bg.start();
        });

        editPane.getChildren().addAll(
                editRow("Name",     nameField),
                editRow("Date/Time", dateField),
                editRow("Address",  addrField),
                editRow("Contact",  contactField),
                editRow("Notes",    notesField),
                editRow("Status",   statusCombo),
                editStatusMsg,
                saveBtn
        );
        card.getChildren().add(editPane);

        // ── Buttons ──────────────────────────────────────────────────────────
        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);
        Button viewBtn = new Button("View Items");
        styleBtn(viewBtn, "#000000");
        viewBtn.setOnAction(e -> showFoodReservationItemsWindow(r));

        editBtn.setOnAction(e -> {
            boolean opening = !editPane.isVisible();
            editPane.setVisible(opening);
            editPane.setManaged(opening);
            editBtn.setText(opening ? "✕ Close Edit" : "Edit");
            String cardKey = "food-" + r.id;
            if (opening) editingCardKeys.add(cardKey); else editingCardKeys.remove(cardKey);
        });

        Button completeBtn = new Button("Complete");
        styleBtn(completeBtn, "green");
        Button cancelBtn = new Button("Cancel");
        styleBtn(cancelBtn, "red");

        if (isDone) { completeBtn.setDisable(true); cancelBtn.setDisable(true); editBtn.setDisable(true); }

        completeBtn.setOnAction(e ->
                markFoodReservationCompleted(r, statusChip, card, completeBtn, cancelBtn));
        cancelBtn.setOnAction(e ->
                markFoodReservationCancelled(r, statusChip, card, completeBtn, cancelBtn));

        buttons.getChildren().addAll(viewBtn, editBtn, completeBtn, cancelBtn);
        card.getChildren().add(buttons);
        return card;
    }

    // ═══════════════════════════════════════════════════════════════
    // Event reservation card — Main Orders Monitor (when date == today)
    // ═══════════════════════════════════════════════════════════════

    private VBox createEventReservationOrderCard(Reservation r) {
        VBox card = new VBox(6);
        card.setPrefWidth(525);
        boolean isDone = "Completed".equals(r.status) || "Cancelled".equals(r.status);
        String borderColor = isDone
                ? ("Completed".equals(r.status) ? "#96F3B6" : "#FECACA") : "#1d4ed8";
        card.setStyle(
                "-fx-background-color: #eff6ff; -fx-border-color: " + borderColor + ";" +
                        "-fx-border-width: 4; -fx-padding: 12;" +
                        "-fx-border-radius: 10; -fx-background-radius: 10;");

        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label badge = new Label("📅 EVENT RESERVE");
        badge.setStyle("-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 7;" +
                "-fx-background-radius: 20; -fx-background-color: #1d4ed8; -fx-text-fill: white;");
        Label nameLabel = new Label(r.name == null ? "Unknown" : r.name);
        nameLabel.setStyle("-fx-font-size: 13; -fx-font-weight: bold; -fx-text-fill: black;");
        HBox.setHgrow(nameLabel, Priority.ALWAYS);
        Label statusChip = buildStatusChip(
                (r.status == null || r.status.isBlank()) ? "Pending" : r.status);
        headerRow.getChildren().addAll(badge, nameLabel, statusChip);

        String timeOnly = (r.date != null && r.date.length() > 10) ? r.date.substring(11) : "";
        Label timeLabel = new Label("🕐  " + (timeOnly.isBlank() ? "No time set" : timeOnly));
        timeLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        String pkgText = (r.packageName != null && !r.packageName.isBlank())
                ? r.packageName
                : (r.orderPackage > 0 ? "Package " + r.orderPackage : "Event Package");
        Label pkgGuestsLabel = new Label("📦  " + pkgText + "   |   👥  " + r.totalGuests + " guests");
        pkgGuestsLabel.setStyle("-fx-font-size: 11; -fx-font-weight: bold; -fx-text-fill: #1e3a8a;");

        Label totalLabel = new Label(String.format("💰  Total: ₱%,.2f", r.price));
        totalLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        String payType = (r.paymentType == null || r.paymentType.isBlank()) ? "Full" : r.paymentType;
        Label payLabel;
        if ("Down".equals(payType) && r.balance > 0) {
            payLabel = new Label("⚠️  Down  |  Balance: ₱" + String.format("%,.2f", r.balance));
            payLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #d97706; -fx-font-weight: bold;");
        } else {
            payLabel = new Label("✅  Fully Paid");
            payLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #16a34a; -fx-font-weight: bold;");
        }

        card.getChildren().addAll(headerRow, timeLabel, pkgGuestsLabel);

        Label contactDisp = new Label();
        if (r.contact != null && !r.contact.isBlank()) {
            contactDisp.setText("📞  " + r.contact);
            contactDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
            card.getChildren().add(contactDisp);
        }
        Label addressDisp = new Label();
        if (r.address != null && !r.address.isBlank()) {
            addressDisp.setText("📍  " + r.address);
            addressDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
            addressDisp.setWrapText(true);
            card.getChildren().add(addressDisp);
        }

        card.getChildren().addAll(totalLabel, payLabel);

        if (r.customOrder != null && !r.customOrder.isBlank()) {
            Label ol = new Label("📋  " + r.customOrder.replace("\n", ", "));
            ol.setStyle("-fx-font-size: 10; -fx-text-fill: #374151; -fx-font-style: italic;");
            ol.setWrapText(true);
            card.getChildren().add(ol);
        }
        Label notesDisp = new Label();
        if (r.notes != null && !r.notes.isBlank()) {
            notesDisp.setText("📝  " + r.notes);
            notesDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280; -fx-font-style: italic;");
            notesDisp.setWrapText(true);
            card.getChildren().add(notesDisp);
        }

        // ── Inline edit panel ────────────────────────────────────────────────
        VBox editPane = new VBox(6);
        editPane.setVisible(false);
        editPane.setManaged(false);
        editPane.setStyle("-fx-padding: 8 0 0 0;");

        TextField nameField    = editField(r.name, "Client name");
        TextField dateField    = editField(r.date, "Date (yyyy-MM-dd HH:mm AM/PM)");
        TextField addrField    = editField(r.address, "Address");
        TextField guestField   = editField(String.valueOf(r.totalGuests), "Total guests");
        TextField contactField = editField(r.contact != null ? r.contact : "", "Contact number");
        TextField notesField   = editField(r.notes != null ? r.notes : "", "Notes");

        ComboBox<String> statusCombo = new ComboBox<>();
        statusCombo.getItems().addAll("Pending", "Confirmed", "Completed", "Cancelled");
        statusCombo.setValue((r.status == null || r.status.isEmpty()) ? "Pending" : r.status);
        statusCombo.setStyle("-fx-font-size: 12px; -fx-background-radius: 6;");
        statusCombo.setPrefWidth(200);

        Label editStatusMsg = new Label("");
        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

        Button editBtn = new Button("Edit");
        styleBtn(editBtn, "#4a6cf7");

        Button saveBtn = new Button("💾  Save Changes");
        saveBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px;" +
                "-fx-background-radius: 8; -fx-padding: 6 14; -fx-cursor: hand;");

        saveBtn.setOnAction(ev -> {
            String newName    = nameField.getText().trim();
            String newDate    = dateField.getText().trim();
            String newAddr    = addrField.getText().trim();
            String newStatus  = statusCombo.getValue();
            String newContact = contactField.getText().trim();
            String newNotes   = notesField.getText().trim();
            int newGuests;
            try { newGuests = Integer.parseInt(guestField.getText().trim()); }
            catch (NumberFormatException ex) { newGuests = r.totalGuests; }

            if (newName.isEmpty() || newDate.isEmpty() || newAddr.isEmpty()) {
                editStatusMsg.setText("Name, date and address are required.");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }
            if (!isValidReservationDatePrefix(newDate)) {
                editStatusMsg.setText("Date must start with yyyy-MM-dd (e.g. 2026-12-06 10:00 AM).");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }

            final int    fg = newGuests;
            final String fn = newName, fd = newDate, fa = newAddr;
            final String fs = newStatus, fc = newContact, fnotes = newNotes;

            Thread bg = new Thread(() -> {
                String completedDate = ("Completed".equals(fs) || "Cancelled".equals(fs))
                        ? LocalDate.now().toString() : null;
                final String fcd = completedDate;

                String sql =
                        "UPDATE Reservation SET NAME_OF_CLIENT=?, DATE=?, ADDRESS=?, " +
                                "TOTAL_GUESTS=?, STATUS_OF_ORDER=?, CONTACT_NUMBER=?, NOTES=?, " +
                                "COMPLETED_DATE=? WHERE ID=?";
                boolean ok = false;
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, fn); ps.setString(2, fd); ps.setString(3, fa);
                    ps.setInt(4, fg);    ps.setString(5, fs);
                    ps.setString(6, fc.isEmpty() ? null : fc);
                    ps.setString(7, fnotes.isEmpty() ? null : fnotes);
                    ps.setString(8, fcd);
                    ps.setInt(9, r.id);
                    ps.executeUpdate();
                    ok = true;
                } catch (SQLException ex) { ex.printStackTrace(); }

                final boolean success = ok;
                javafx.application.Platform.runLater(() -> {
                    if (success) {
                        r.name = fn; r.date = fd; r.address = fa;
                        r.totalGuests = fg; r.status = fs;
                        r.contact = fc; r.notes = fnotes;
                        if (fcd != null) r.completedDate = fcd;

                        nameLabel.setText(r.name);
                        timeLabel.setText("🕐  " + ((r.date != null && r.date.length() > 10)
                                ? r.date.substring(11) : "No time set"));
                        pkgGuestsLabel.setText("📦  " + pkgText + "   |   👥  " + fg + " guests");
                        contactDisp.setText("📞  " + r.contact);
                        addressDisp.setText("📍  " + r.address);
                        if (r.notes != null && !r.notes.isBlank()) {
                            notesDisp.setText("📝  " + r.notes);
                        }
                        updateChip(statusChip, fs);

                        editStatusMsg.setText("✅ Saved successfully!");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

                        new Thread(() -> {
                            try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                            javafx.application.Platform.runLater(() -> {
                                editPane.setVisible(false);
                                editPane.setManaged(false);
                                editStatusMsg.setText("");
                                editBtn.setText("Edit");
                                editingCardKeys.remove("event-" + r.id);
                                cardCache.remove("event-" + r.id);
                                rebuildOrderMonitor();
                                loadReservations();
                            });
                        }).start();

                        updateStats();
                        loadReservationDates();
                    } else {
                        editStatusMsg.setText("❌ Save failed. Please try again.");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                    }
                });
            }, "POS-SaveEventReserveFromMonitor");
            bg.setDaemon(true);
            bg.start();
        });

        editPane.getChildren().addAll(
                editRow("Name",      nameField),
                editRow("Date/Time", dateField),
                editRow("Address",   addrField),
                editRow("Guests",    guestField),
                editRow("Contact",   contactField),
                editRow("Notes",     notesField),
                editRow("Status",    statusCombo),
                editStatusMsg,
                saveBtn
        );
        card.getChildren().add(editPane);

        // ── Buttons ──────────────────────────────────────────────────────────
        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);
        Button infoBtn = new Button("Info");
        styleBtn(infoBtn, "#000000");
        infoBtn.setOnAction(e -> showInfoWindow(r));

        editBtn.setOnAction(e -> {
            boolean opening = !editPane.isVisible();
            editPane.setVisible(opening);
            editPane.setManaged(opening);
            editBtn.setText(opening ? "✕ Close Edit" : "Edit");
            String cardKey = "event-" + r.id;
            if (opening) editingCardKeys.add(cardKey); else editingCardKeys.remove(cardKey);
        });

        Button completeBtn = new Button("Complete");
        styleBtn(completeBtn, "green");
        Button cancelBtn = new Button("Cancel");
        styleBtn(cancelBtn, "red");

        if (isDone) { completeBtn.setDisable(true); cancelBtn.setDisable(true); editBtn.setDisable(true); }

        completeBtn.setOnAction(e ->
                markEventReservationCompletedFromMonitor(r, statusChip, completeBtn, cancelBtn));
        cancelBtn.setOnAction(e ->
                markFoodReservationCancelled(r, statusChip, card, completeBtn, cancelBtn));

        buttons.getChildren().addAll(infoBtn, editBtn, completeBtn, cancelBtn);
        card.getChildren().add(buttons);
        return card;
    }

    private void markEventReservationCompletedFromMonitor(Reservation r, Label statusChip,
                                                          Button completeBtn, Button cancelBtn) {
        String payType = (r.paymentType == null || r.paymentType.isBlank()) ? "Full" : r.paymentType;
        if ("Down".equals(payType) && r.balance > 0) {
            showSettleBalanceDialog(r, () ->
                    doCompleteEventReservationFromMonitor(r, completeBtn, cancelBtn, true));
        } else {
            doCompleteEventReservationFromMonitor(r, completeBtn, cancelBtn, false);
        }
    }

    private void doCompleteEventReservationFromMonitor(Reservation r,
                                                       Button completeBtn, Button cancelBtn,
                                                       boolean settleBalance) {
        completeBtn.setDisable(true);
        cancelBtn.setDisable(true);
        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection()) {
                if (settleBalance) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE Reservation SET BALANCE = 0, AMOUNT_PAID = PRICE, " +
                                    "PAYMENT_TYPE = 'Full' WHERE ID = ?")) {
                        ps.setInt(1, r.id);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed', " +
                                "COMPLETED_DATE = ? WHERE ID = ?")) {
                    ps.setString(1, LocalDate.now().toString());
                    ps.setInt(2, r.id);
                    ps.executeUpdate();
                }
                javafx.application.Platform.runLater(() -> {
                    r.status = "Completed";
                    r.completedDate = LocalDate.now().toString();
                    updateStats();
                    loadReservationDates();
                    rebuildOrderMonitor();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() -> {
                    completeBtn.setDisable(false);
                    cancelBtn.setDisable(false);
                    new Alert(Alert.AlertType.ERROR, "Failed to complete reservation.").show();
                });
            }
        }, "POS-CompleteEventReserveMonitor");
        t.setDaemon(true);
        t.start();
    }

    // ═══════════════════════════════════════════════════════════════
    // Food reservation complete / cancel — Orders Monitor
    // ═══════════════════════════════════════════════════════════════

    private void markFoodReservationCompleted(Reservation r, Label statusChip,
                                              VBox card, Button completeBtn, Button cancelBtn) {
        String payType = (r.paymentType == null || r.paymentType.isBlank()) ? "Full" : r.paymentType;
        if ("Down".equals(payType) && r.balance > 0) {
            showSettleBalanceDialog(r, () ->
                    doCompleteFoodReservation(r, statusChip, card, completeBtn, cancelBtn, true));
        } else {
            doCompleteFoodReservation(r, statusChip, card, completeBtn, cancelBtn, false);
        }
    }

    private void showSettleBalanceDialog(Reservation r, Runnable onConfirmed) {
        Stage s = new Stage();
        s.initModality(Modality.APPLICATION_MODAL);
        s.setTitle("Settle Remaining Balance");
        s.setResizable(false);

        Label title = new Label("Settle Remaining Balance");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        Label info = new Label(r.name + " remaining balance:\n₱" +
                String.format("%,.2f", r.balance));
        info.setStyle("-fx-font-size: 13px; -fx-text-fill: #6b7280;");
        info.setWrapText(true);
        Label inputLabel = new Label("Enter Amount Paid (₱)");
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
            s.close();
            onConfirmed.run();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefHeight(42);
        cancelBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
        cancelBtn.setOnAction(ev -> s.close());

        HBox btnRow = new HBox(10, confirmBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        VBox layout = new VBox(12, title, info, inputLabel, amountField, errorLabel, btnRow);
        layout.setStyle("-fx-padding: 24; -fx-background-color: #ffffff;");
        s.setScene(new Scene(layout, 380, 280));
        s.showAndWait();
    }

    /**
     * Completes a food reservation. Deduction now goes through
     * ReservationDAO.deductInventoryByReservationId() /
     * deductPackagingByReservationId() — the structural mirror of
     * OrderDAO.deductInventoryByOrderId() / deductPackagingByOrderId() used
     * for regular orders — reading from reservation_food_items /
     * reservation_packaging instead of parsing the customOrder text.
     */
    private void doCompleteFoodReservation(Reservation r, Label statusChip,
                                           VBox card, Button completeBtn, Button cancelBtn,
                                           boolean settleBalance) {
        // ── Guard: disable buttons immediately so a double-click during the
        //    background DB round-trip can't fire this twice and double-deduct
        //    inventory/packaging for the same reservation. ──
        completeBtn.setDisable(true);
        cancelBtn.setDisable(true);

        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection()) {
                if (settleBalance) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE Reservation SET BALANCE = 0, AMOUNT_PAID = PRICE, " +
                                    "PAYMENT_TYPE = 'Full' WHERE ID = ?")) {
                        ps.setInt(1, r.id);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed', " +
                                "COMPLETED_DATE = ? WHERE ID = ?")) {
                    ps.setString(1, LocalDate.now().toString());
                    ps.setInt(2, r.id);
                    ps.executeUpdate();
                }

                // Deduction only happens here, on completion — never at creation
                // time — using the same structured pattern as regular orders.
                ReservationDAO.deductInventoryByReservationId(r.id);
                ReservationDAO.deductPackagingByReservationId(r.id);
                List<String> lowStock = ReservationDAO.getLowStockWarningsByReservationId(r.id);

                javafx.application.Platform.runLater(() -> {
                    r.status = "Completed";
                    r.completedDate = LocalDate.now().toString();
                    updateStats();
                    loadReservationDates();
                    BackgroundRefreshService.getInstance().forceRefreshInventory();
                    rebuildOrderMonitor();

                    if (!lowStock.isEmpty()) {
                        showLowStockAlert(lowStock);
                    }
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() -> {
                    completeBtn.setDisable(false);
                    cancelBtn.setDisable(false);
                    new Alert(Alert.AlertType.ERROR, "Failed to complete reservation.").show();
                });
            }
        }, "POS-CompleteFoodReserve");
        t.setDaemon(true);
        t.start();
    }

    private void markFoodReservationCancelled(Reservation r, Label statusChip,
                                              VBox card, Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "UPDATE Reservation SET STATUS_OF_ORDER = 'Cancelled', " +
                                 "COMPLETED_DATE = ? WHERE ID = ?")) {
                ps.setString(1, LocalDate.now().toString());
                ps.setInt(2, r.id);
                ps.executeUpdate();
                javafx.application.Platform.runLater(() -> {
                    r.status = "Cancelled";
                    r.completedDate = LocalDate.now().toString();
                    updateStats();
                    loadReservationDates();
                    rebuildOrderMonitor();
                });
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR, "Failed to cancel reservation.").show());
            }
        }, "POS-CancelFoodReserve");
        t.setDaemon(true);
        t.start();
    }

    // ═══════════════════════════════════════════════════════════════
    // Low stock alert (dialog) — used by both order & reservation paths
    // ═══════════════════════════════════════════════════════════════

    private void showLowStockAlert(List<String> lowStockItems) {
        StringBuilder warning = new StringBuilder(
                "⚠️  The following ingredient(s) are running LOW on stock after this reservation:\n\n");
        for (String name : lowStockItems) {
            warning.append("  • ").append(name).append("\n");
        }
        warning.append("\nPlease restock soon.");

        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Low Stock Warning");
        alert.setHeaderText("Some ingredients are low on stock!");
        alert.setContentText(warning.toString());
        alert.getDialogPane().setMinWidth(480);
        alert.show();
    }

    // ═══════════════════════════════════════════════════════════════
    // Manual refresh
    // ═══════════════════════════════════════════════════════════════

    @FXML
    private void handleRefreshOrders() {
        BackgroundRefreshService.getInstance().forceRefreshAll();
        loadReservations();
        loadReservationDates();
        buildCalendar();
        updateStats();
        rebuildOrderMonitor();
    }

    // ═══════════════════════════════════════════════════════════════
    // Reservation Monitor — load / filter / render
    // ═══════════════════════════════════════════════════════════════

    private void loadReservations() {
        if (reservationList == null) return;
        Thread t = new Thread(() -> {
            List<Reservation> list = getActiveReservations();
            javafx.application.Platform.runLater(() -> rebuildReservationList(list));
        }, "POS-LoadReservations");
        t.setDaemon(true);
        t.start();
    }

    private void rebuildReservationList(List<Reservation> reservations) {
        if (reservationList == null) return;
        if (!openReservationEditIds.isEmpty()) {
            System.out.println("[ReservationList] Edit open — skipping rebuild.");
            return;
        }

        reservationList.getChildren().clear();

        List<Reservation> events = new ArrayList<>();
        List<Reservation> foods  = new ArrayList<>();
        for (Reservation r : reservations) {
            if ("Food".equalsIgnoreCase(r.type)) foods.add(r);
            else events.add(r);
        }

        if (events.isEmpty() && foods.isEmpty()) {
            Label empty = new Label("No active reservations.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
            reservationList.getChildren().add(empty);
            return;
        }

        if (!events.isEmpty()) {
            HBox evtHdr = makeSectionHeader("📅  EVENT RESERVATIONS", "#000000");
            reservationList.getChildren().add(evtHdr);
            for (Reservation r : events)
                reservationList.getChildren().add(createEditableReservationCard(r));
        }

        if (!foods.isEmpty()) {
            HBox foodHdr = makeSectionHeader("🍽  FOOD RESERVATIONS  (UPCOMING)", "#22c55e");
            reservationList.getChildren().add(foodHdr);
            for (Reservation r : foods)
                reservationList.getChildren().add(createEditableReservationCard(r));
        }
    }

    private void filterReservations(String keyword) {
        if (reservationList == null) return;
        if (!openReservationEditIds.isEmpty()) return;
        Thread t = new Thread(() -> {
            List<Reservation> list = getActiveReservations();
            if (!keyword.isEmpty())
                list.removeIf(r -> r.name == null ||
                        !r.name.toLowerCase().contains(keyword.toLowerCase()));
            javafx.application.Platform.runLater(() -> rebuildReservationList(list));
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

    private List<Reservation> getActiveReservations() {
        List<Reservation> list = new ArrayList<>();
        String today = LocalDate.now().toString();
        String sql =
                "SELECT * FROM Reservation " +
                        "WHERE (STATUS_OF_ORDER IS NULL OR TRIM(STATUS_OF_ORDER) = '' " +
                        "       OR (UPPER(TRIM(STATUS_OF_ORDER)) <> 'COMPLETED' AND UPPER(TRIM(STATUS_OF_ORDER)) <> 'CANCELLED')) " +
                        "AND SUBSTRING(TRIM(COALESCE(DATE, '')), 1, 10) <> ? " +
                        "ORDER BY DATE ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, today);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapReservation(rs));
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // ═══════════════════════════════════════════════════════════════
    // Editable reservation card
    // ═══════════════════════════════════════════════════════════════

    private VBox createEditableReservationCard(Reservation r) {
        VBox card = new VBox(5);

        String borderLeft  = "Event".equalsIgnoreCase(r.type) ? "#000000" : "#22c55e";
        String borderColor = "Event".equalsIgnoreCase(r.type) ? "#9ca3af" : "#bbf7d0";

        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: " + borderColor + " " + borderColor +
                        " " + borderColor + " " + borderLeft + ";" +
                        "-fx-border-width: 1 1 1 5;" +
                        "-fx-padding: 10 10 10 12;" +
                        "-fx-border-radius: 8;" +
                        "-fx-background-radius: 8;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 8, 0.2, 0, 2);");

        String typeText = (r.type == null || r.type.isEmpty()) ? "UNKNOWN" : r.type.toUpperCase();
        String typeBg   = "EVENT".equals(typeText) ? "#000000" : "#22c55e";
        Label typeLabel = new Label(typeText);
        typeLabel.setStyle(
                "-fx-font-size: 10px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 3 8;" +
                        "-fx-background-radius: 12;" +
                        "-fx-background-color: " + typeBg + ";" +
                        "-fx-text-fill: white;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 4, 0.3, 0, 1);");

        Label nameDisp = new Label("Client: " + r.name);
        nameDisp.setStyle("-fx-font-weight: bold; -fx-text-fill: black; -fx-font-size: 12;");
        Label dateDisp = new Label("Date: " + r.date);
        dateDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
        Label pkgDisp  = new Label("Pkg: " + (r.orderPackage > 0 ? "Package " + r.orderPackage : "-") +
                "  |  Guests: " + r.totalGuests);
        pkgDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");
        Label addrDisp = new Label("Addr: " + r.address);
        addrDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #9ca3af;");

        // Contact
        if (r.contact != null && !r.contact.isBlank()) {
            Label contactDisp = new Label("📞  " + r.contact);
            contactDisp.setStyle("-fx-font-size: 11; -fx-text-fill: #374151;");
            card.getChildren().addAll(typeLabel, nameDisp, dateDisp, pkgDisp, addrDisp, contactDisp);
        } else {
            card.getChildren().addAll(typeLabel, nameDisp, dateDisp, pkgDisp, addrDisp);
        }

        String statusText  = (r.status == null || r.status.isEmpty()) ? "Pending" : r.status;
        Label statusDisp   = new Label("* " + statusText);
        String statusColor = "Completed".equals(r.status) ? "#16a34a"
                : "Cancelled".equals(r.status) ? "#dc2626" : "#d97706";
        statusDisp.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " +
                statusColor + ";");

        String paymentType = (r.paymentType == null || r.paymentType.isEmpty())
                ? "Full" : r.paymentType;
        Label paymentDisp;
        if ("Down".equals(paymentType) && r.balance > 0) {
            paymentDisp = new Label("Balance: ₱" + String.format("%,.2f", r.balance) + " remaining");
            paymentDisp.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #d97706;");
        } else {
            paymentDisp = new Label("Fully Paid");
            paymentDisp.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        }

        card.getChildren().addAll(statusDisp, paymentDisp);

        VBox editPane = new VBox(6);
        editPane.setVisible(false);
        editPane.setManaged(false);
        editPane.setStyle("-fx-padding: 8 0 0 0;");

        TextField nameField    = editField(r.name, "Client name");
        TextField dateField    = editField(r.date, "Date (yyyy-MM-dd HH:mm AM/PM)");
        TextField addrField    = editField(r.address, "Address");
        TextField guestField   = editField(String.valueOf(r.totalGuests), "Total guests");
        TextField contactField = editField(r.contact != null ? r.contact : "", "Contact number");
        TextField notesField   = editField(r.notes != null ? r.notes : "", "Notes");

        ComboBox<String> statusCombo = new ComboBox<>();
        statusCombo.getItems().addAll("Pending", "Confirmed", "Completed", "Cancelled");
        statusCombo.setValue(statusText);
        statusCombo.setStyle("-fx-font-size: 12px; -fx-background-radius: 6;");
        statusCombo.setPrefWidth(200);

        Label editStatusMsg = new Label("");
        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

        Button infoBtn   = new Button("Info");
        Button editBtn   = new Button("Edit");
        Button doneBtn   = new Button("Done");
        Button cancelBtn = new Button("Cancel");

        Button saveBtn = new Button("💾  Save Changes");
        saveBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px;" +
                "-fx-background-radius: 8; -fx-padding: 6 14; -fx-cursor: hand;");

        saveBtn.setOnAction(ev -> {
            String newName    = nameField.getText().trim();
            String newDate    = dateField.getText().trim();
            String newAddr    = addrField.getText().trim();
            String newStatus  = statusCombo.getValue();
            String newContact = contactField.getText().trim();
            String newNotes   = notesField.getText().trim();
            int newGuests;
            try { newGuests = Integer.parseInt(guestField.getText().trim()); }
            catch (NumberFormatException ex) { newGuests = r.totalGuests; }

            if (newName.isEmpty() || newDate.isEmpty() || newAddr.isEmpty()) {
                editStatusMsg.setText("Name, date and address are required.");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }
            if (!isValidReservationDatePrefix(newDate)) {
                editStatusMsg.setText("Date must start with yyyy-MM-dd (e.g. 2026-12-06 10:00 AM).");
                editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                return;
            }

            final int    fg      = newGuests;
            final String fn      = newName, fd = newDate, fa = newAddr;
            final String fs      = newStatus, fc = newContact, fnotes = newNotes;
            final String oldStatus = r.status;
            final String oldDate   = r.date;

            Thread bg = new Thread(() -> {
                String completedDate = null;
                if ("Completed".equals(fs) || "Cancelled".equals(fs)) {
                    completedDate = LocalDate.now().toString();
                }
                final String fcd = completedDate;

                String sql =
                        "UPDATE Reservation SET NAME_OF_CLIENT=?, DATE=?, ADDRESS=?, " +
                                "TOTAL_GUESTS=?, STATUS_OF_ORDER=?, CONTACT_NUMBER=?, NOTES=?, " +
                                "COMPLETED_DATE=? WHERE ID=?";
                boolean ok = false;
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, fn); ps.setString(2, fd); ps.setString(3, fa);
                    ps.setInt(4, fg);    ps.setString(5, fs);
                    ps.setString(6, fc.isEmpty() ? null : fc);
                    ps.setString(7, fnotes.isEmpty() ? null : fnotes);
                    ps.setString(8, fcd);
                    ps.setInt(9, r.id);
                    ps.executeUpdate();
                    ok = true;
                } catch (SQLException ex) { ex.printStackTrace(); }

                // ── Deduction now keys off "is this a Food reservation
                //    transitioning into Completed", same condition style as
                //    regular orders. Reads structured reservation_food_items /
                //    reservation_packaging instead of parsing customOrder. ──
                List<String> lowStock = new ArrayList<>();
                boolean shouldDeduct = ok
                        && "Completed".equals(fs)
                        && !"Completed".equals(oldStatus)
                        && "Food".equalsIgnoreCase(r.type);

                if (shouldDeduct) {
                    ReservationDAO.deductInventoryByReservationId(r.id);
                    ReservationDAO.deductPackagingByReservationId(r.id);
                    lowStock = ReservationDAO.getLowStockWarningsByReservationId(r.id);
                    BackgroundRefreshService.getInstance().forceRefreshInventory();
                }

                final boolean success  = ok;
                final List<String> ls  = lowStock;
                final boolean deducted = shouldDeduct;
                final boolean dateChanged = oldDate == null ? fd != null : !oldDate.equals(fd);

                javafx.application.Platform.runLater(() -> {
                    if (success) {
                        r.name = fn; r.date = fd; r.address = fa;
                        r.totalGuests = fg; r.status = fs;
                        r.contact = fc; r.notes = fnotes;
                        if (fcd != null) r.completedDate = fcd;

                        nameDisp.setText("Client: " + fn);
                        dateDisp.setText("Date: " + fd);
                        addrDisp.setText("Addr: " + fa);
                        pkgDisp.setText("Pkg: " + (r.orderPackage > 0
                                ? "Package " + r.orderPackage : "-") + "  |  Guests: " + fg);
                        String sc = "Completed".equals(fs) ? "#16a34a"
                                : "Cancelled".equals(fs) ? "#dc2626" : "#d97706";
                        statusDisp.setText("* " + fs);
                        statusDisp.setStyle("-fx-font-size: 10px; -fx-font-weight: bold;" +
                                "-fx-text-fill: " + sc + ";");

                        editStatusMsg.setText("✅ Saved successfully!");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #16a34a;");

                        new Thread(() -> {
                            try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                            javafx.application.Platform.runLater(() -> {
                                editPane.setVisible(false);
                                editPane.setManaged(false);
                                editStatusMsg.setText("");
                                editBtn.setText("Edit");
                                openReservationEditIds.remove(r.id);
                                editingCardKeys.remove("food-" + r.id);
                                editingCardKeys.remove("event-" + r.id);
                                cardCache.remove("food-" + r.id);
                                cardCache.remove("event-" + r.id);

                                if (dateChanged || "Completed".equals(fs) || "Cancelled".equals(fs)) {
                                    loadReservations();
                                    rebuildOrderMonitor();
                                }
                            });
                        }).start();

                        updateStats();
                        loadReservationDates();

                        if (deducted && !ls.isEmpty()) {
                            showLowStockAlert(ls);
                        }
                    } else {
                        editStatusMsg.setText("❌ Save failed. Please try again.");
                        editStatusMsg.setStyle("-fx-font-size: 11px; -fx-text-fill: #dc2626;");
                    }
                });
            }, "POS-SaveReservation");
            bg.setDaemon(true);
            bg.start();
        });

        editPane.getChildren().addAll(
                editRow("Name",     nameField),
                editRow("Date/Time", dateField),
                editRow("Address",  addrField),
                editRow("Guests",   guestField),
                editRow("Contact",  contactField),
                editRow("Notes",    notesField),
                editRow("Status",   statusCombo),
                editStatusMsg,
                saveBtn
        );

        HBox buttons = new HBox(8);
        buttons.setPadding(new Insets(6, 0, 0, 0));
        buttons.setAlignment(Pos.CENTER_LEFT);

        infoBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: white;" +
                "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 7 14;" +
                "-fx-background-radius: 8; -fx-cursor: hand;");
        editBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 7 14;" +
                "-fx-background-radius: 8; -fx-cursor: hand;");
        doneBtn.setStyle("-fx-background-color: #22c55e; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 7 14;" +
                "-fx-background-radius: 8; -fx-cursor: hand;");
        cancelBtn.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white;" +
                "-fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 7 14;" +
                "-fx-background-radius: 8; -fx-cursor: hand;");

        if ("Completed".equals(r.status) || "Cancelled".equals(r.status)) {
            doneBtn.setDisable(true); cancelBtn.setDisable(true);
        }

        infoBtn.setOnAction(e -> showInfoWindow(r));

        editBtn.setOnAction(e -> {
            boolean opening = !editPane.isVisible();
            editPane.setVisible(opening);
            editPane.setManaged(opening);
            editBtn.setText(opening ? "✕ Close Edit" : "Edit");
            if (opening) {
                openReservationEditIds.add(r.id);
            } else {
                openReservationEditIds.remove(r.id);
            }
        });

        doneBtn.setOnAction(e ->
                handleCompleteClick(r, statusDisp, paymentDisp, doneBtn, cancelBtn));
        cancelBtn.setOnAction(e ->
                markAsCancelled(r, statusDisp, cancelBtn, doneBtn));

        buttons.getChildren().addAll(infoBtn, editBtn, doneBtn, cancelBtn);
        card.getChildren().addAll(editPane, buttons);
        return card;
    }

    private TextField editField(String value, String prompt) {
        TextField tf = new TextField(value == null ? "" : value);
        tf.setPromptText(prompt);
        tf.setStyle("-fx-font-size: 12px; -fx-background-radius: 6;" +
                "-fx-border-radius: 6; -fx-border-color: #e5e7eb; -fx-padding: 6;");
        return tf;
    }

    private HBox editRow(String labelText, javafx.scene.Node control) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        Label lbl = new Label(labelText + ":");
        lbl.setMinWidth(65);
        lbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #6b7280; -fx-font-weight: bold;");
        HBox.setHgrow(control, Priority.ALWAYS);
        if (control instanceof Control c) c.setMaxWidth(Double.MAX_VALUE);
        row.getChildren().addAll(lbl, control);
        return row;
    }

    // ═══════════════════════════════════════════════════════════════
    // Calendar
    // ═══════════════════════════════════════════════════════════════

    private void loadReservationDates() {
        Thread t = new Thread(() -> {
            Map<String, Set<String>> types = fetchReservationDateTypesFromDb();
            javafx.application.Platform.runLater(() -> {
                reservationDateTypes = types;
                buildCalendar();
            });
        }, "POS-LoadReservationDates");
        t.setDaemon(true);
        t.start();
    }

    private Map<String, Set<String>> fetchReservationDateTypesFromDb() {
        Map<String, Set<String>> map = new HashMap<>();
        String sql =
                "SELECT SUBSTRING(DATE, 1, 10) AS res_date, TYPE_OF_RESERVATION " +
                        "FROM Reservation " +
                        "WHERE (STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '' " +
                        "       OR (STATUS_OF_ORDER <> 'Cancelled' AND STATUS_OF_ORDER <> 'Completed'))";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String date = rs.getString("res_date");
                String type = rs.getString("TYPE_OF_RESERVATION");
                if (date != null && type != null)
                    map.computeIfAbsent(date, k -> new HashSet<>()).add(type);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return map;
    }

    private void buildCalendar() {
        if (calendarGrid == null) return;
        calendarGrid.getChildren().clear();

        monthYearLabel.setText(
                currentYearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                        + " " + currentYearMonth.getYear());

        String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        for (int i = 0; i < days.length; i++) {
            Label dh = new Label(days[i]);
            dh.setStyle("-fx-font-size: 10px; -fx-font-weight: bold;" +
                    "-fx-text-fill: #000000; -fx-alignment: center;");
            dh.setMinWidth(38);
            dh.setAlignment(Pos.CENTER);
            calendarGrid.add(dh, i, 0);
        }

        LocalDate firstDay  = currentYearMonth.atDay(1);
        int startCol        = firstDay.getDayOfWeek().getValue() % 7;
        int daysInMonth     = currentYearMonth.lengthOfMonth();
        int row = 1, col    = startCol;

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date    = currentYearMonth.atDay(day);
            String dateStr    = date.toString();
            Set<String> types = reservationDateTypes.getOrDefault(dateStr, Collections.emptySet());
            boolean hasFood   = types.contains("Food");
            boolean hasEvent  = types.stream().anyMatch(t2 -> !"Food".equalsIgnoreCase(t2));
            boolean isToday   = date.equals(LocalDate.now());
            boolean hasBoth   = hasFood && hasEvent;

            StackPane cell = buildCalendarCell(day, dateStr, hasFood, hasEvent, hasBoth, isToday);
            calendarGrid.add(cell, col, row);
            col++;
            if (col > 6) { col = 0; row++; }
        }
    }

    private StackPane buildCalendarCell(int day, String dateStr,
                                        boolean hasFood, boolean hasEvent,
                                        boolean hasBoth, boolean isToday) {
        StackPane cell = new StackPane();
        cell.setMinWidth(38);
        cell.setMinHeight(32);
        boolean hasAny = hasFood || hasEvent;

        if (hasBoth) {
            cell.setStyle("-fx-background-color: #22c55e; -fx-background-radius: 6;" +
                    (isToday ? "-fx-border-color:#555555; -fx-border-width:2; -fx-border-radius:6; " : ""));
            Region redTri = new Region();
            redTri.setStyle("-fx-background-color:#000000; -fx-background-radius: 6;" +
                    "-fx-shape:\"M 38 0 L 38 32 L 0 32 Z\";");
            redTri.setMinWidth(38); redTri.setMinHeight(32);
            redTri.setMouseTransparent(true);
            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setStyle("-fx-font-size:11px;-fx-font-weight:bold; -fx-text-fill:white;");
            dayLabel.setMouseTransparent(true);
            cell.getChildren().addAll(redTri, dayLabel);
        } else if (hasFood) {
            cell.setStyle("-fx-background-color:#22c55e;-fx-background-radius:6;" +
                    (isToday ? "-fx-border-color:#000;-fx-border-width:2;-fx-border-radius:6;" : ""));
            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:white;");
            cell.getChildren().add(dayLabel);
        } else if (hasEvent) {
            cell.setStyle("-fx-background-color:#000000;-fx-background-radius:6;" +
                    (isToday ? "-fx-border-color:#000;-fx-border-width:2;-fx-border-radius:6;" : ""));
            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:white;");
            cell.getChildren().add(dayLabel);
        } else if (isToday) {
            cell.setStyle("-fx-background-color:#555555;-fx-background-radius:6;");
            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:white;");
            cell.getChildren().add(dayLabel);
        } else {
            cell.setStyle("-fx-background-color:transparent;-fx-background-radius:6;");
            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setStyle("-fx-font-size:12px;-fx-text-fill:#6b7280;");
            cell.getChildren().add(dayLabel);
        }

        if (hasAny) {
            cell.setStyle(cell.getStyle() + "-fx-cursor:hand;");
            cell.setOnMouseClicked(e -> showReservationsForDate(dateStr));
            Tooltip.install(cell, new Tooltip(
                    (hasBoth ? "Food & Event" : (hasFood ? "Food" : "Event")) +
                            " reservation(s) on " + dateStr));
        }
        return cell;
    }

    private void showReservationsForDate(String dateStr) {
        if (calendarReservationList == null) return;
        calendarReservationList.getChildren().clear();
        selectedDateLabel.setText("Loading...");

        Thread t = new Thread(() -> {
            List<Map<String, Object>> rows = new ArrayList<>();
            String sql =
                    "SELECT * FROM Reservation " +
                            "WHERE SUBSTRING(DATE, 1, 10) = ? " +
                            "AND (STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '' " +
                            "     OR STATUS_OF_ORDER <> 'Cancelled') " +
                            "ORDER BY DATE ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, dateStr);
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id",      rs.getInt("ID"));
                    row.put("type",    rs.getString("TYPE_OF_RESERVATION"));
                    row.put("name",    rs.getString("NAME_OF_CLIENT"));
                    row.put("date",    rs.getString("DATE"));
                    row.put("status",  rs.getString("STATUS_OF_ORDER"));
                    row.put("address", rs.getString("ADDRESS"));
                    row.put("guests",  rs.getInt("TOTAL_GUESTS"));
                    row.put("price",   rs.getDouble("PRICE"));
                    row.put("payType", rs.getString("PAYMENT_TYPE"));
                    row.put("balance", rs.getDouble("BALANCE"));
                    row.put("contact", rs.getString("CONTACT_NUMBER"));
                    row.put("notes",   rs.getString("NOTES"));
                    rows.add(row);
                }
            } catch (SQLException e) { e.printStackTrace(); }

            javafx.application.Platform.runLater(() -> {
                selectedDateLabel.setText("Reservations on " + dateStr + ":");
                calendarReservationList.getChildren().clear();
                if (rows.isEmpty()) {
                    Label none = new Label("No reservations for this date.");
                    none.setStyle("-fx-text-fill:#aaaaaa;-fx-font-size:11px;");
                    calendarReservationList.getChildren().add(none);
                    return;
                }
                for (Map<String, Object> row : rows)
                    calendarReservationList.getChildren().add(buildCalendarReservationCard(row));
            });
        }, "POS-ShowReservationsForDate");
        t.setDaemon(true);
        t.start();
    }

    private VBox buildCalendarReservationCard(Map<String, Object> row) {
        int    id      = (Integer) row.get("id");
        String type    = (String)  row.get("type");
        String name    = (String)  row.get("name");
        String date    = (String)  row.get("date");
        String status  = (String)  row.get("status");
        String address = (String)  row.get("address");
        int    guests  = (Integer) row.get("guests");
        double price   = (Double)  row.get("price");
        String payType = (String)  row.get("payType");
        double balance = (Double)  row.get("balance");
        String contact = (String)  row.get("contact");
        String notes   = (String)  row.get("notes");

        VBox card = new VBox(4);
        boolean isFood = "Food".equalsIgnoreCase(type);
        String accentColor = isFood ? "#22c55e" : "#000000";
        String bgColor     = isFood ? "#f0fdf4" : "#f9fafb";
        card.setStyle("-fx-background-color:" + bgColor + ";-fx-padding:8 10;" +
                "-fx-background-radius:8;-fx-border-color:" + accentColor + ";" +
                "-fx-border-width:0 0 0 3;-fx-border-radius:0;");

        HBox topRow = new HBox(6);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label typeBadge = new Label(type == null ? "?" : type.toUpperCase());
        typeBadge.setStyle("-fx-font-size:8px;-fx-font-weight:bold;-fx-padding:1 5;" +
                "-fx-background-radius:4;-fx-background-color:" + accentColor +
                ";-fx-text-fill:white;");
        Label nameLbl = new Label(name == null ? "Unknown" : name);
        nameLbl.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:black;");
        HBox.setHgrow(nameLbl, Priority.ALWAYS);

        String statText = (status == null || status.isBlank()) ? "Pending" : status;
        String statBg   = "Completed".equals(status) ? "#dcfce7"
                : "Cancelled".equals(status) ? "#fee2e2" : "#fef3c7";
        String statFg   = "Completed".equals(status) ? "#166534"
                : "Cancelled".equals(status) ? "#991b1b" : "#92400e";
        Label statBadge = new Label(statText);
        statBadge.setStyle("-fx-font-size:8px;-fx-font-weight:bold;-fx-padding:1 6;" +
                "-fx-background-radius:10;-fx-background-color:" + statBg +
                ";-fx-text-fill:" + statFg + ";");
        topRow.getChildren().addAll(typeBadge, nameLbl, statBadge);

        String timeOnly = (date != null && date.length() > 10) ? date.substring(11) : "";
        Label timeLbl = new Label("🕐 " + (timeOnly.isBlank() ? "No time" : timeOnly));
        timeLbl.setStyle("-fx-font-weight:bold;-fx-font-size:9px;-fx-text-fill:#000000;");

        String priceStr = price <= 0 ? "Not set" : "₱" + String.format("%,.2f", price);
        String payStr   = (payType == null || payType.isBlank()) ? "Full" : payType;
        String balStr   = ("Down".equals(payStr) && balance > 0)
                ? "  |  Balance: ₱" + String.format("%,.2f", balance) : "";
        Label priceLbl = new Label("💰 " + priceStr + "  •  " + payStr + balStr);
        priceLbl.setStyle("-fx-font-weight:bold;-fx-font-size:9px;-fx-text-fill:#000000;");

        card.getChildren().addAll(topRow, timeLbl, priceLbl);

        if (!isFood && guests > 0) {
            Label gl = new Label("👥 " + guests + " guests");
            gl.setStyle("-fx-font-weight:bold;-fx-font-size:9px;-fx-text-fill:#000000;");
            card.getChildren().add(gl);
        }
        if (contact != null && !contact.isBlank()) {
            Label cl = new Label("📞 " + contact);
            cl.setStyle("-fx-font-weight:bold;-fx-font-size:9px;-fx-text-fill:#000000;");
            card.getChildren().add(cl);
        }
        if (notes != null && !notes.isBlank()) {
            Label nl = new Label("📝 " + notes);
            nl.setStyle("-fx-font-weight:bold;-fx-font-size:9px;" +
                    "-fx-text-fill:#000000;-fx-font-style:italic;");
            nl.setWrapText(true);
            card.getChildren().add(nl);
        }

        Button infoBtn = new Button("Info");
        infoBtn.setStyle("-fx-font-size:10px;-fx-background-color:" + accentColor + ";" +
                "-fx-background-radius:5;-fx-cursor:hand;-fx-padding:2 8;-fx-text-fill:white;");
        infoBtn.setOnAction(e -> showCalendarReservationInfo(id));
        card.getChildren().add(infoBtn);
        return card;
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
                    Reservation r = mapReservation(rs);

                    String payType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;
                    boolean isFood = "Food".equalsIgnoreCase(r.type);

                    StringBuilder sb = new StringBuilder();
                    sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
                    sb.append("  RESERVATION DETAILS\n");
                    sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
                    sb.append("Name        : ").append(r.name == null || r.name.isBlank() ? "N/A" : r.name).append("\n");
                    sb.append("Type        : ").append(r.type == null ? "N/A" : r.type).append("\n");
                    sb.append("Date        : ").append(r.date == null || r.date.isBlank() ? "N/A" : r.date).append("\n");
                    if (!isFood) {
                        String pkgDisplay = (r.packageName == null || r.packageName.isBlank())
                                ? (r.orderPackage > 0 ? "Package " + r.orderPackage : "N/A")
                                : r.packageName;
                        sb.append("Package     : ").append(pkgDisplay).append("\n");
                        sb.append("Total Guests: ").append(r.totalGuests).append("\n");
                    }
                    sb.append("Contact     : ").append(r.contact == null || r.contact.isBlank() ? "N/A" : r.contact).append("\n");
                    sb.append("Address     : ").append(r.address == null || r.address.isBlank() ? "N/A" : r.address).append("\n");
                    sb.append("Status      : ").append(r.status == null || r.status.isBlank() ? "Pending" : r.status).append("\n");
                    sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
                    sb.append("Price       : ").append(
                            r.price <= 0 ? "Not set" : "₱" + String.format("%,.2f", r.price)).append("\n");
                    sb.append("Pay Type    : ").append(payType).append("\n");
                    sb.append("Amount Paid : ₱").append(String.format("%,.2f", r.amountPaid)).append("\n");
                    sb.append("Balance     : ").append(
                            r.balance <= 0 ? "None" : "₱" + String.format("%,.2f", r.balance)).append("\n");
                    sb.append("Completed   : ").append(
                            r.completedDate == null || r.completedDate.isEmpty() ? "N/A" : r.completedDate).append("\n");
                    sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

                    final String finalInfo = sb.toString();

                    javafx.application.Platform.runLater(() -> {
                        Stage infoStage = new Stage();
                        infoStage.initModality(Modality.APPLICATION_MODAL);
                        infoStage.setTitle("Reservation Info — " + (r.name == null ? "" : r.name));
                        infoStage.setResizable(false);

                        Label infoLabel = new Label(finalInfo);
                        infoLabel.setWrapText(true);
                        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 12px; -fx-padding: 10;");

                        VBox layout = new VBox(10, infoLabel);
                        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

                        // ── Package Selected (Event) or Food Order (Food) ──────────
                        VBox bottomSection = new VBox(6);
                        bottomSection.setStyle(
                                "-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb;" +
                                        "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;" +
                                        "-fx-padding: 10;");

                        if (isFood) {
                            String orderSummary = (r.customOrder == null || r.customOrder.isBlank())
                                    ? "No food order recorded." : r.customOrder;
                            Label orderTitle = new Label("🍽  Food Order:");
                            orderTitle.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
                            Label orderLabel = new Label(orderSummary);
                            orderLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #111827;");
                            orderLabel.setWrapText(true);
                            bottomSection.getChildren().addAll(orderTitle, orderLabel);
                        } else {
                            String pkgDisplay = (r.packageName == null || r.packageName.isBlank())
                                    ? (r.orderPackage > 0 ? "Package " + r.orderPackage : "No package selected")
                                    : r.packageName;
                            String pkgPrice = r.price > 0 ? "  —  ₱" + String.format("%,.2f", r.price) : "";
                            Label pkgTitle = new Label("📦  Package Selected:");
                            pkgTitle.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
                            Label pkgLabel = new Label(pkgDisplay + pkgPrice);
                            pkgLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111827;");
                            Button viewPkgBtn = new Button("📦  View This Package");
                            viewPkgBtn.setStyle(
                                    "-fx-background-color: #4a6cf7; -fx-text-fill: white; -fx-font-weight: bold;" +
                                            "-fx-font-size: 12px; -fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand;");
                            viewPkgBtn.setMaxWidth(Double.MAX_VALUE);
                            if (r.packageName == null || r.packageName.isBlank()) {
                                viewPkgBtn.setDisable(true);
                            } else {
                                viewPkgBtn.setOnAction(e -> showEventPackageDetailsWindow(r));
                            }
                            bottomSection.getChildren().addAll(pkgTitle, pkgLabel, viewPkgBtn);
                        }

                        layout.getChildren().add(bottomSection);

                        // ── Notes ────────────────────────────────────────────────────
                        VBox notesSection = new VBox(4);
                        notesSection.setStyle(
                                "-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb;" +
                                        "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;" +
                                        "-fx-padding: 10;");
                        Label notesTitle = new Label("📝  Notes:");
                        notesTitle.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
                        Label notesLabel = new Label(r.notes == null || r.notes.isBlank() ? "None" : r.notes);
                        notesLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #111827; -fx-font-style: italic;");
                        notesLabel.setWrapText(true);
                        notesSection.getChildren().addAll(notesTitle, notesLabel);
                        layout.getChildren().add(notesSection);

                        Button closeBtn = new Button("Close");
                        closeBtn.setOnAction(e -> infoStage.close());
                        closeBtn.setStyle(
                                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                                        "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");

                        HBox closeBtnRow = new HBox(closeBtn);
                        closeBtnRow.setAlignment(Pos.CENTER_RIGHT);
                        layout.getChildren().add(closeBtnRow);

                        ScrollPane scroll = new ScrollPane(layout);
                        scroll.setFitToWidth(true);
                        scroll.setStyle("-fx-background-color: white; -fx-background: white;");

                        infoStage.setScene(new Scene(scroll, 440, 640));
                        infoStage.showAndWait();
                    });
                }
            } catch (SQLException e) { e.printStackTrace(); }
        }, "POS-CalendarResInfo");
        t.setDaemon(true);
        t.start();
    }
    // ═══════════════════════════════════════════════════════════════
    // Reservation Monitor — complete / cancel
    // ═══════════════════════════════════════════════════════════════

    private void handleCompleteClick(Reservation r, Label statusLabel, Label paymentLabel,
                                     Button completeBtn, Button cancelBtn) {
        String paymentType = (r.paymentType == null || r.paymentType.isEmpty())
                ? "Full" : r.paymentType;
        if ("Down".equals(paymentType) && r.balance > 0) {
            showSettleBalanceDialog(r, () ->
                    settleBalanceAndComplete(r, statusLabel, paymentLabel, completeBtn, cancelBtn));
        } else {
            markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
        }
    }

    private void settleBalanceAndComplete(Reservation r, Label statusLabel, Label paymentLabel,
                                          Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "UPDATE Reservation SET BALANCE=0,AMOUNT_PAID=PRICE," +
                                 "PAYMENT_TYPE='Full' WHERE ID=?")) {
                stmt.setInt(1, r.id);
                stmt.executeUpdate();
                r.amountPaid = r.price; r.balance = 0; r.paymentType = "Full";
            } catch (SQLException e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() ->
                        new Alert(Alert.AlertType.ERROR, "Failed to update payment status.").show());
                return;
            }
            javafx.application.Platform.runLater(() -> {
                paymentLabel.setText("Fully Paid");
                paymentLabel.setStyle(
                        "-fx-font-size:10px;-fx-font-weight:bold;-fx-text-fill:#16a34a;");
                markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
            });
        }, "POS-SettleBalance");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Marks a reservation (Event or Food) as Completed from the Reservation
     * Monitor's "Done" button. For Food reservations, deduction now uses
     * ReservationDAO.deductInventoryByReservationId() /
     * deductPackagingByReservationId() — same structured pattern as orders
     * and the Orders Monitor's food-reservation completion path.
     */
    private void markAsCompleted(Reservation r, Label statusLabel,
                                 Button completeBtn, Button cancelBtn) {
        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "UPDATE Reservation SET STATUS_OF_ORDER='Completed', " +
                                 "COMPLETED_DATE=? WHERE ID=?")) {
                ps.setString(1, LocalDate.now().toString());
                ps.setInt(2, r.id);
                ps.executeUpdate();

                List<String> lowStock = new ArrayList<>();
                if ("Food".equalsIgnoreCase(r.type)) {
                    ReservationDAO.deductInventoryByReservationId(r.id);
                    ReservationDAO.deductPackagingByReservationId(r.id);
                    lowStock = ReservationDAO.getLowStockWarningsByReservationId(r.id);
                    BackgroundRefreshService.getInstance().forceRefreshInventory();
                }

                final List<String> ls = lowStock;
                javafx.application.Platform.runLater(() -> {
                    r.status = "Completed";
                    r.completedDate = LocalDate.now().toString();
                    statusLabel.setText("* Completed");
                    statusLabel.setStyle(
                            "-fx-font-size:10px;-fx-font-weight:bold;-fx-text-fill:#16a34a;");
                    completeBtn.setDisable(true);
                    cancelBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                    loadReservations();

                    if (!ls.isEmpty()) {
                        showLowStockAlert(ls);
                    }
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

    private void markAsCancelled(Reservation r, Label statusLabel,
                                 Button cancelBtn, Button completeBtn) {
        Thread t = new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "UPDATE Reservation SET STATUS_OF_ORDER='Cancelled', " +
                                 "COMPLETED_DATE=? WHERE ID=?")) {
                ps.setString(1, LocalDate.now().toString());
                ps.setInt(2, r.id);
                ps.executeUpdate();
                javafx.application.Platform.runLater(() -> {
                    r.status = "Cancelled";
                    r.completedDate = LocalDate.now().toString();
                    statusLabel.setText("* Cancelled");
                    statusLabel.setStyle(
                            "-fx-font-size:10px;-fx-font-weight:bold;-fx-text-fill:#dc2626;");
                    cancelBtn.setDisable(true);
                    completeBtn.setDisable(true);
                    updateStats();
                    loadReservationDates();
                    loadReservations();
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

    // ═══════════════════════════════════════════════════════════════
    // Info windows
    // ═══════════════════════════════════════════════════════════════

    private void showInfoWindow(Reservation r) {
        Stage infoStage = new Stage();
        infoStage.initModality(Modality.APPLICATION_MODAL);
        infoStage.setTitle("Reservation Info — " + r.name);

        String payType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;

        String info =
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "  RESERVATION DETAILS\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "Name        : " + r.name + "\n" +
                        "Type        : " + (r.type == null ? "N/A" : r.type) + "\n" +
                        "Date        : " + r.date + "\n" +
                        "Contact     : " + (r.contact == null || r.contact.isEmpty() ? "N/A" : r.contact) + "\n" +
                        "Address     : " + (r.address == null || r.address.isEmpty() ? "N/A" : r.address) + "\n" +
                        "Total Guests: " + r.totalGuests + "\n" +
                        "Status      : " + (r.status == null || r.status.isEmpty() ? "Pending" : r.status) + "\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "Price       : " + (r.price <= 0 ? "Not set" : "₱" + String.format("%,.2f", r.price)) + "\n" +
                        "Pay Type    : " + payType + "\n" +
                        "Amount Paid : ₱" + String.format("%,.2f", r.amountPaid) + "\n" +
                        "Balance     : " + (r.balance <= 0 ? "None" : "₱" + String.format("%,.2f", r.balance)) + "\n" +
                        "Completed   : " + (r.completedDate == null || r.completedDate.isEmpty() ? "N/A" : r.completedDate) + "\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";

        Label infoLabel = new Label(info);
        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 12px; -fx-padding: 10;");

        VBox bottomSection = new VBox(6);
        bottomSection.setStyle(
                "-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb;" +
                        "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;" +
                        "-fx-padding: 10;");

        boolean isFood = "Food".equalsIgnoreCase(r.type);

        if (isFood) {
            String orderSummary = (r.customOrder == null || r.customOrder.isBlank())
                    ? "No food order recorded." : r.customOrder;
            Label orderTitle = new Label("🍽  Food Order:");
            orderTitle.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
            Label orderLabel = new Label(orderSummary);
            orderLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #111827;");
            orderLabel.setWrapText(true);
            Button viewOrderBtn = new Button("🍽  View This Food Order");
            viewOrderBtn.setStyle(
                    "-fx-background-color: #22c55e; -fx-text-fill: white; -fx-font-weight: bold;" +
                            "-fx-font-size: 12px; -fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand;");
            viewOrderBtn.setMaxWidth(Double.MAX_VALUE);
            if (r.customOrder == null || r.customOrder.isBlank()) {
                viewOrderBtn.setDisable(true);
            } else {
                viewOrderBtn.setOnAction(e -> showFoodOrderDetailsWindow(r));
            }
            bottomSection.getChildren().addAll(orderTitle, orderLabel, viewOrderBtn);
        } else {
            String pkgDisplay = (r.packageName == null || r.packageName.isBlank())
                    ? (r.orderPackage > 0 ? "Package " + r.orderPackage : "No package selected")
                    : r.packageName;
            String pkgPrice = r.price > 0 ? "  —  ₱" + String.format("%,.2f", r.price) : "";
            Label pkgTitle = new Label("📦  Package Selected:");
            pkgTitle.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
            Label pkgLabel = new Label(pkgDisplay + pkgPrice);
            pkgLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            Button viewPkgBtn = new Button("📦  View This Package");
            viewPkgBtn.setStyle(
                    "-fx-background-color: #4a6cf7; -fx-text-fill: white; -fx-font-weight: bold;" +
                            "-fx-font-size: 12px; -fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand;");
            viewPkgBtn.setMaxWidth(Double.MAX_VALUE);
            if (r.packageName == null || r.packageName.isBlank()) {
                viewPkgBtn.setDisable(true);
            } else {
                viewPkgBtn.setOnAction(e -> showEventPackageDetailsWindow(r));
            }
            bottomSection.getChildren().addAll(pkgTitle, pkgLabel, viewPkgBtn);
        }

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> infoStage.close());
        closeBtn.setStyle(
                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                        "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");

        HBox closeBtnRow = new HBox(closeBtn);
        closeBtnRow.setAlignment(Pos.CENTER_RIGHT);

        VBox layout = new VBox(10, infoLabel, bottomSection, closeBtnRow);
        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: white; -fx-background: white;");

        infoStage.setScene(new Scene(scroll, 440, 580));
        infoStage.showAndWait();
    }

    private void showFoodOrderDetailsWindow(Reservation r) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Food Order — " + r.name);

        VBox layout = new VBox(10);
        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

        Label header = new Label("🍽  Food Order for: " + r.name);
        header.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        String dateStr = (r.date != null && r.date.length() >= 10) ? r.date.substring(0, 10) : "N/A";
        String timeStr = (r.date != null && r.date.length() > 10) ? r.date.substring(11) : "";
        Label subHeader = new Label("📅  " + dateStr + (timeStr.isBlank() ? "" : "   🕐  " + timeStr));
        subHeader.setStyle("-fx-font-size: 11px; -fx-text-fill: #6b7280;");

        layout.getChildren().addAll(header, subHeader, new Separator());

        String[] dishNames = r.customOrder.split("\\n");

        if (dishNames.length == 0) {
            Label empty = new Label("No food items found.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12px;");
            layout.getChildren().add(empty);
        } else {
            for (String rawName : dishNames) {
                String dishName = rawName.trim()
                        .replaceAll("^[•\\-\\*]+\\s*", "")
                        .replaceAll("\\s+x\\d+$", "");
                if (dishName.isEmpty()) continue;

                VBox dishCard = new VBox(4);
                dishCard.setStyle(
                        "-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb;" +
                                "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;" +
                                "-fx-padding: 10;");

                HBox dishHeader = new HBox(8);
                dishHeader.setAlignment(Pos.CENTER_LEFT);

                Button expandBtn = new Button("▶");
                expandBtn.setStyle(
                        "-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                                "-fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 4;" +
                                "-fx-padding: 3 7; -fx-cursor: hand;");
                expandBtn.setMinWidth(30);

                Label dishLabel = new Label("🍴  " + dishName);
                dishLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111827;");
                HBox.setHgrow(dishLabel, Priority.ALWAYS);
                dishHeader.getChildren().addAll(expandBtn, dishLabel);

                VBox ingredientBox = new VBox(5);
                ingredientBox.setVisible(false);
                ingredientBox.setManaged(false);
                ingredientBox.setStyle("-fx-padding: 5 0 0 10;");

                final boolean[] loaded = {false};
                expandBtn.setOnAction(e -> {
                    boolean isOpen = ingredientBox.isVisible();
                    if (!isOpen) {
                        if (!loaded[0]) {
                            loadIngredientsByFoodName(dishName, ingredientBox);
                            loaded[0] = true;
                        }
                        ingredientBox.setVisible(true);
                        ingredientBox.setManaged(true);
                        expandBtn.setText("▼");
                        expandBtn.setStyle("-fx-background-color: #22c55e; -fx-text-fill: white;" +
                                "-fx-font-size: 10px; -fx-font-weight: bold;" +
                                "-fx-background-radius: 4; -fx-padding: 3 7; -fx-cursor: hand;");
                    } else {
                        ingredientBox.setVisible(false);
                        ingredientBox.setManaged(false);
                        expandBtn.setText("▶");
                        expandBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                                "-fx-font-size: 10px; -fx-font-weight: bold;" +
                                "-fx-background-radius: 4; -fx-padding: 3 7; -fx-cursor: hand;");
                    }
                });

                dishCard.getChildren().addAll(dishHeader, ingredientBox);
                layout.getChildren().add(dishCard);
            }
        }

        layout.getChildren().add(new Separator());
        Label totalLabel = new Label(String.format("💰  Total: ₱%,.2f", r.price));
        totalLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #059669;");

        Button closeBtn = new Button("Close");
        closeBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
        closeBtn.setOnAction(e -> stage.close());

        HBox bottomRow = new HBox(10, totalLabel, closeBtn);
        bottomRow.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(totalLabel, Priority.ALWAYS);
        layout.getChildren().add(bottomRow);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: white; -fx-background: white;");
        stage.setScene(new Scene(scroll, 460, 540));
        stage.showAndWait();
    }

    private void showEventPackageDetailsWindow(Reservation r) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Package Details — " + r.name);

        VBox layout = new VBox(10);
        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

        Label header = new Label("📦  Package Details");
        header.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        Label clientLabel = new Label("👤  Client: " + r.name);
        clientLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");
        layout.getChildren().addAll(header, clientLabel, new Separator());

        String pkgName    = r.packageName == null ? "" : r.packageName.trim();
        String description = "";
        double pkgPrice    = r.price;

        String sql = "SELECT description, price FROM packages WHERE package_name = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pkgName);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                description = rs.getString("description");
                pkgPrice    = rs.getDouble("price");
            }
        } catch (SQLException e) { e.printStackTrace(); }

        VBox pkgCard = new VBox(6);
        pkgCard.setStyle("-fx-background-color: #f0f4ff; -fx-border-color: #4a6cf7;" +
                "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8; -fx-padding: 12;");
        Label pkgNameLabel = new Label("📦  " + (pkgName.isEmpty() ? "Unknown Package" : pkgName));
        pkgNameLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1e3a8a;");
        Label pkgPriceLabel = new Label("₱" + String.format("%,.2f", pkgPrice));
        pkgPriceLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");
        pkgCard.getChildren().addAll(pkgNameLabel, pkgPriceLabel);
        layout.getChildren().add(pkgCard);

        Label inclTitle = new Label("📋  Package Inclusions:");
        inclTitle.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        layout.getChildren().add(inclTitle);

        if (description == null || description.isBlank()) {
            Label noDesc = new Label("No description available for this package.");
            noDesc.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
            layout.getChildren().add(noDesc);
        } else {
            String[] lines = description.split("\\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                String display = trimmed.startsWith("-") ? trimmed : "• " + trimmed;
                Label lineLabel = new Label(display);
                lineLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151; -fx-padding: 1 0;");
                lineLabel.setWrapText(true);
                layout.getChildren().add(lineLabel);
            }
        }

        if (r.customOrder != null && !r.customOrder.isBlank()) {
            layout.getChildren().add(new Separator());
            Label dishesTitle = new Label("🍽  Dishes Selected:");
            dishesTitle.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
            layout.getChildren().add(dishesTitle);

            String[] dishLines = r.customOrder.split("\\n");
            for (String dishLine : dishLines) {
                String trimmed = dishLine.trim();
                if (trimmed.isEmpty()) continue;
                int colonIdx = trimmed.indexOf(':');
                if (colonIdx == -1) continue;

                String category  = trimmed.substring(0, colonIdx).trim();
                String dishesStr  = trimmed.substring(colonIdx + 1).trim();

                Label catLabel = new Label("• " + category + ":");
                catLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold;" +
                        "-fx-text-fill: #4a6cf7; -fx-padding: 4 0 0 0;");
                layout.getChildren().add(catLabel);

                if (!dishesStr.isEmpty()) {
                    for (String dish : dishesStr.split(",")) {
                        String d = dish.trim();
                        if (d.isEmpty()) continue;
                        Label dishLabel = new Label("    ◦ " + d);
                        dishLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151; -fx-padding: 1 0;");
                        layout.getChildren().add(dishLabel);
                    }
                }
            }
        }

        layout.getChildren().add(new Separator());
        Button closeBtn = new Button("Close");
        closeBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
        closeBtn.setOnAction(e -> stage.close());
        HBox closeBtnRow = new HBox(closeBtn);
        closeBtnRow.setAlignment(Pos.CENTER_RIGHT);
        layout.getChildren().add(closeBtnRow);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: white; -fx-background: white;");
        stage.setScene(new Scene(scroll, 440, 500));
        stage.showAndWait();
    }

    private void loadIngredientsByFoodName(String foodName, VBox container) {
        container.getChildren().clear();

        String findFoodSql = "SELECT id FROM foods WHERE LOWER(TRIM(name)) = LOWER(TRIM(?))";
        int foodId = -1;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(findFoodSql)) {
            ps.setString(1, foodName);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodId = rs.getInt("id");
        } catch (SQLException e) {
            e.printStackTrace();
            Label err = new Label("Error looking up food.");
            err.setStyle("-fx-text-fill: #dc2626; -fx-font-size: 11px;");
            container.getChildren().add(err);
            return;
        }

        if (foodId == -1) {
            Label notFound = new Label("  \"" + foodName + "\" not found in menu.");
            notFound.setStyle("-fx-text-fill: #d97706; -fx-font-size: 11px; -fx-font-style: italic;");
            container.getChildren().add(notFound);
            return;
        }

        String ingSql = "SELECT name, quantity FROM food_ingredients WHERE food_id = ?";
        boolean hasIngredients = false;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(ingSql)) {
            ps.setInt(1, foodId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                hasIngredients = true;
                String ingName = rs.getString("name");
                String qty     = rs.getString("quantity");
                CheckBox cb = new CheckBox(ingName + "  (" + qty + ")");
                cb.setStyle("-fx-font-size: 12px; -fx-padding: 2 5; -fx-text-fill: #374151;");
                container.getChildren().add(cb);
            }
            if (!hasIngredients) {
                Label noRec = new Label("📭  No recipe added yet for this dish.");
                noRec.setStyle("-fx-font-size: 11px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
                container.getChildren().add(noRec);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            Label err = new Label("⚠️  Failed to load ingredients.");
            err.setStyle("-fx-text-fill: #dc2626; -fx-font-size: 11px;");
            container.getChildren().add(err);
        }
    }

    private void showFoodReservationItemsWindow(Reservation r) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Food Reservation Info — " + r.name);

        String dateStr = (r.date != null && r.date.length() >= 10) ? r.date.substring(0, 10) : "N/A";
        String timeStr = (r.date != null && r.date.length() > 10) ? r.date.substring(11) : "";
        String payType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;

        String info =
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "  FOOD RESERVATION DETAILS\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "Name        : " + (r.name == null ? "N/A" : r.name) + "\n" +
                        "Date        : " + dateStr + (timeStr.isBlank() ? "" : "  " + timeStr) + "\n" +
                        "Contact     : " + (r.contact == null || r.contact.isEmpty() ? "N/A" : r.contact) + "\n" +
                        "Address     : " + (r.address == null || r.address.isEmpty() ? "N/A" : r.address) + "\n" +
                        "Status      : " + (r.status == null || r.status.isEmpty() ? "Pending" : r.status) + "\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "Total       : ₱" + String.format("%,.2f", r.price) + "\n" +
                        "Pay Type    : " + payType + "\n" +
                        "Amount Paid : ₱" + String.format("%,.2f", r.amountPaid) + "\n" +
                        "Balance     : " + (r.balance <= 0 ? "None" : "₱" + String.format("%,.2f", r.balance)) + "\n" +
                        "Completed   : " + (r.completedDate == null || r.completedDate.isEmpty() ? "N/A" : r.completedDate) + "\n";

        if (r.notes != null && !r.notes.isBlank()) {
            info += "Notes       : " + r.notes + "\n";
        }

        info += "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";

        Label infoLabel = new Label(info);
        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 12px; -fx-padding: 10;");
        infoLabel.setWrapText(true);

        VBox layout = new VBox(10, infoLabel);
        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

        Label itemsHeader = new Label("🍽  Food Items:");
        itemsHeader.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
        layout.getChildren().addAll(new Separator(), itemsHeader);

        if (r.customOrder == null || r.customOrder.isBlank()) {
            Label empty = new Label("No food order recorded.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12px;");
            layout.getChildren().add(empty);
        } else {
            String[] dishNames = r.customOrder.split("\\n");
            for (String rawName : dishNames) {
                String dishName = rawName.trim()
                        .replaceAll("^[•\\-\\*]+\\s*", "")
                        .replaceAll("\\s+x\\d+$", "");
                if (dishName.isEmpty()) continue;

                VBox dishCard = new VBox(4);
                dishCard.setStyle("-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb;" +
                        "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8;" +
                        "-fx-padding: 10;");

                HBox dishHeader = new HBox(8);
                dishHeader.setAlignment(Pos.CENTER_LEFT);

                Button expandBtn = new Button("▶");
                expandBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                        "-fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 4;" +
                        "-fx-padding: 3 7; -fx-cursor: hand;");
                expandBtn.setMinWidth(30);

                Label dishLabel = new Label("🍴  " + dishName);
                dishLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111827;");
                HBox.setHgrow(dishLabel, Priority.ALWAYS);
                dishHeader.getChildren().addAll(expandBtn, dishLabel);

                VBox ingredientBox = new VBox(5);
                ingredientBox.setVisible(false);
                ingredientBox.setManaged(false);
                ingredientBox.setStyle("-fx-padding: 5 0 0 10;");

                final boolean[] loaded = {false};
                expandBtn.setOnAction(e -> {
                    boolean isOpen = ingredientBox.isVisible();
                    if (!isOpen) {
                        if (!loaded[0]) {
                            loadIngredientsByFoodName(dishName, ingredientBox);
                            loaded[0] = true;
                        }
                        ingredientBox.setVisible(true);
                        ingredientBox.setManaged(true);
                        expandBtn.setText("▼");
                        expandBtn.setStyle("-fx-background-color: #22c55e; -fx-text-fill: white;" +
                                "-fx-font-size: 10px; -fx-font-weight: bold;" +
                                "-fx-background-radius: 4; -fx-padding: 3 7; -fx-cursor: hand;");
                    } else {
                        ingredientBox.setVisible(false);
                        ingredientBox.setManaged(false);
                        expandBtn.setText("▶");
                        expandBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                                "-fx-font-size: 10px; -fx-font-weight: bold;" +
                                "-fx-background-radius: 4; -fx-padding: 3 7; -fx-cursor: hand;");
                    }
                });

                dishCard.getChildren().addAll(dishHeader, ingredientBox);
                layout.getChildren().add(dishCard);
            }
        }

        layout.getChildren().add(new Separator());
        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> stage.close());
        closeBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
        HBox closeBtnRow = new HBox(closeBtn);
        closeBtnRow.setAlignment(Pos.CENTER_RIGHT);
        layout.getChildren().add(closeBtnRow);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: white; -fx-background: white;");
        stage.setScene(new Scene(scroll, 460, 560));
        stage.show();
    }

    // ═══════════════════════════════════════════════════════════════
    // Shared helpers
    // ═══════════════════════════════════════════════════════════════

    private void styleBtn(Button btn, String bg) {
        btn.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:white;-fx-font-weight:bold;" +
                "-fx-font-size:11px;-fx-padding:5 10;-fx-background-radius:7;-fx-cursor:hand;");
    }

    private Label buildStatusChip(String status) {
        Label chip = new Label(status);
        String bg = "Completed".equals(status) ? "#dcfce7"
                : "Cancelled".equals(status) ? "#fee2e2" : "#fef3c7";
        String fg = "Completed".equals(status) ? "#166534"
                : "Cancelled".equals(status) ? "#991b1b" : "#92400e";
        chip.setStyle("-fx-font-size:10px;-fx-font-weight:bold;-fx-padding:2 8;" +
                "-fx-background-radius:20;-fx-background-color:" + bg +
                ";-fx-text-fill:" + fg + ";");
        return chip;
    }

    private void updateChip(Label chip, String status) {
        chip.setText(status);
        String bg = "Completed".equals(status) ? "#dcfce7"
                : "Cancelled".equals(status) ? "#fee2e2" : "#fef3c7";
        String fg = "Completed".equals(status) ? "#166534"
                : "Cancelled".equals(status) ? "#991b1b" : "#92400e";
        chip.setStyle("-fx-font-size:10px;-fx-font-weight:bold;-fx-padding:2 8;" +
                "-fx-background-radius:20;-fx-background-color:" + bg +
                ";-fx-text-fill:" + fg + ";");
    }

    private Reservation mapReservation(ResultSet rs) throws SQLException {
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
        r.completedDate = rs.getString("COMPLETED_DATE");
        return r;
    }

    private void showOrderItemsWindow(Order o) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Order Info — Order #" + o.getId());

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

        String customer = (o.getCustomerName() == null || o.getCustomerName().isBlank())
                ? "Unknown" : o.getCustomerName();
        String pm = (o.getPaymentMethod() == null || o.getPaymentMethod().isBlank())
                ? "Cash" : o.getPaymentMethod();
        String phone = (o.getPhoneNumber() == null || o.getPhoneNumber().isBlank())
                ? "N/A" : o.getPhoneNumber();
        String location = (o.getLocation() == null || o.getLocation().isBlank())
                ? "N/A" : o.getLocation();
        String deliveryTime = (o.getDeliveryTime() == null || o.getDeliveryTime().isBlank())
                ? "N/A" : o.getDeliveryTime();
        String notes = (o.getNotes() == null || o.getNotes().isBlank())
                ? "None" : o.getNotes();
        String status = (o.getStatus() == null || o.getStatus().isBlank())
                ? "Pending" : o.getStatus();

        String info =
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "  ORDER DETAILS\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "Order #     : " + o.getId() + "\n" +
                        "Customer    : " + customer + "\n" +
                        "Date        : " + o.getOrderDate().format(fmt) + "\n" +
                        "Contact     : " + phone + "\n" +
                        "Address     : " + location + "\n" +
                        "Deliver At  : " + deliveryTime + "\n" +
                        "Status      : " + status + "\n" +
                        "Delivered   : " + (o.isDelivered() ? "Yes" : "No") + "\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "Total       : ₱" + String.format("%,.2f", o.getTotalAmount()) + "\n" +
                        "Payment     : " + pm + "\n";

        if ("Cash".equalsIgnoreCase(pm) && o.getAmountReceived() > 0) {
            info += "Received    : ₱" + String.format("%,.2f", o.getAmountReceived()) + "\n"
                    + "Change      : ₱" + String.format("%,.2f", o.getChangeAmount()) + "\n";
        }
        if ("GCash".equalsIgnoreCase(pm) && o.getGcashReference() != null && !o.getGcashReference().isBlank()) {
            info += "GCash Ref   : " + o.getGcashReference() + "\n";
        }

        info += "Notes       : " + notes + "\n" +
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";

        Label infoLabel = new Label(info);
        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 12px; -fx-padding: 10;");
        infoLabel.setWrapText(true);

        VBox layout = new VBox(10, infoLabel);
        layout.setStyle("-fx-padding: 20; -fx-background-color: white;");

        // ── Items section ─────────────────────────────────────────────────────
        List<OrderDetail> details = OrderDAO.getOrderDetails(o.getId());
        Label itemsHeader = new Label("🧾  Items Ordered:");
        itemsHeader.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
        layout.getChildren().addAll(new Separator(), itemsHeader);

        if (details.isEmpty()) {
            layout.getChildren().add(new Label("No items found for this order."));
        } else {
            for (OrderDetail d : details) {
                Label item = new Label(String.format("%-20s x%-3d  ₱%.2f  ->  ₱%.2f",
                        d.getFoodName(), d.getQuantity(), d.getPrice(), d.getSubtotal()));
                item.setStyle("-fx-font-family: monospace; -fx-font-size: 12;");
                layout.getChildren().add(item);
            }
        }

        Label totalLine = new Label(String.format("%-28s ₱%.2f", "TOTAL:", o.getTotalAmount()));
        totalLine.setStyle("-fx-font-family: monospace; -fx-font-size: 13;" +
                "-fx-font-weight: bold; -fx-padding: 6 0 0 0;");
        layout.getChildren().addAll(new Separator(), totalLine);

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> stage.close());
        closeBtn.setStyle(
                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                        "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 16;");
        HBox closeBtnRow = new HBox(closeBtn);
        closeBtnRow.setAlignment(Pos.CENTER_RIGHT);
        layout.getChildren().add(closeBtnRow);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: white; -fx-background: white;");
        stage.setScene(new Scene(scroll, 460, 560));
        stage.showAndWait();
    }

    // ═══════════════════════════════════════════════════════════════
    // Reservation data class
    // ═══════════════════════════════════════════════════════════════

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