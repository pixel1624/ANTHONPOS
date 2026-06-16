package com.example.orderingsystem.Home;

import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Order.OrderDAO;
import com.example.orderingsystem.Order.OrderDetail;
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

public class HomeController {

    // Reservation Monitor
    @FXML private VBox reservationList;
    @FXML private TextField reservationSearchField;

    // Orders Monitor
    @FXML private VBox orderMonitorList;

    // Stats labels
    @FXML private Label ordersCountLabel;
    @FXML private Label reservationsCountLabel;

    // Calendar
    @FXML private GridPane calendarGrid;
    @FXML private Label monthYearLabel;
    @FXML private Label selectedDateLabel;
    @FXML private VBox calendarReservationList;

    private YearMonth currentYearMonth = YearMonth.now();
    private Set<String> reservationDates = new HashSet<>();

    @FXML
    public void initialize() {
        loadReservations();
        loadOrderMonitor();
        updateStats();
        loadReservationDates();
        buildCalendar();

        if (reservationSearchField != null) {
            reservationSearchField.textProperty().addListener((obs, oldVal, newVal) -> {
                filterReservations(newVal.trim());
            });
        }
    }

    // ─────────────────────────────────────────────
    // CALENDAR
    // ─────────────────────────────────────────────

    private void loadReservationDates() {
        reservationDates.clear();
        String sql = "SELECT DISTINCT SUBSTRING(DATE, 1, 10) as res_date FROM Reservation " +
                "WHERE STATUS_OF_ORDER != 'Cancelled' OR STATUS_OF_ORDER IS NULL";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String d = rs.getString("res_date");
                if (d != null) reservationDates.add(d);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void buildCalendar() {
        calendarGrid.getChildren().clear();

        monthYearLabel.setText(
                currentYearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                        + " " + currentYearMonth.getYear()
        );

        String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        for (int i = 0; i < days.length; i++) {
            Label dayHeader = new Label(days[i]);
            dayHeader.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; " +
                            "-fx-text-fill: #9ca3af; -fx-alignment: center;");
            dayHeader.setMinWidth(38);
            dayHeader.setAlignment(Pos.CENTER);
            calendarGrid.add(dayHeader, i, 0);
        }

        LocalDate firstDay = currentYearMonth.atDay(1);
        int startCol = firstDay.getDayOfWeek().getValue() % 7;
        int daysInMonth = currentYearMonth.lengthOfMonth();
        int row = 1, col = startCol;

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date = currentYearMonth.atDay(day);
            String dateStr = date.toString();
            boolean hasReservation = reservationDates.contains(dateStr);
            boolean isToday = date.equals(LocalDate.now());

            Label dayLabel = new Label(String.valueOf(day));
            dayLabel.setMinWidth(38);
            dayLabel.setMinHeight(32);
            dayLabel.setAlignment(Pos.CENTER);

            String base = "-fx-font-size: 12px; -fx-background-radius: 6; -fx-cursor: hand; -fx-alignment: center;";

            if (isToday && hasReservation) {
                dayLabel.setStyle(base + "-fx-background-color: #000000; -fx-text-fill: white; -fx-font-weight: bold;");
            } else if (isToday) {
                dayLabel.setStyle(base + "-fx-background-color: black; -fx-font-weight: bold; -fx-text-fill: white;");
            } else if (hasReservation) {
                dayLabel.setStyle(base + "-fx-background-color: #d1d5db; -fx-text-fill: #000000; -fx-font-weight: bold;");
            } else {
                dayLabel.setStyle(base + "-fx-background-color: transparent; -fx-text-fill: #6b7280;");
            }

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
        calendarReservationList.getChildren().clear();
        selectedDateLabel.setText("Reservations on " + dateStr + ":");

        String sql = "SELECT * FROM Reservation WHERE SUBSTRING(DATE, 1, 10) = ? " +
                "AND (STATUS_OF_ORDER != 'Cancelled' OR STATUS_OF_ORDER IS NULL) ORDER BY DATE ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, dateStr);
            ResultSet rs = stmt.executeQuery();
            boolean found = false;

            while (rs.next()) {
                found = true;
                String type   = rs.getString("TYPE_OF_RESERVATION");
                String name   = rs.getString("NAME_OF_CLIENT");
                String time   = rs.getString("DATE");
                String status = rs.getString("STATUS_OF_ORDER");
                String timeOnly = time != null && time.length() > 10 ? time.substring(11) : "";

                HBox entry = new HBox(8);
                entry.setStyle(
                        "-fx-background-color: #f9fafb; -fx-padding: 6 8;" +
                                "-fx-background-radius: 6; -fx-border-color: #e5e7eb;" +
                                "-fx-border-width: 1; -fx-border-radius: 6;");
                entry.setAlignment(Pos.CENTER_LEFT);

                Label typeTag = new Label(type == null ? "?" : type.toUpperCase());

                String tagBg = "EVENT".equalsIgnoreCase(type)
                        ? "#000000"
                        : "#22c55e";

                typeTag.setStyle(
                        "-fx-font-size: 9px; -fx-font-weight: bold; " +
                                "-fx-background-color: " + tagBg + "; " +
                                "-fx-text-fill: white; " +
                                "-fx-padding: 2 5; -fx-background-radius: 4;");

                Label nameLabel = new Label(name);
                nameLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: black; -fx-font-weight: bold;");
                HBox.setHgrow(nameLabel, Priority.ALWAYS);

                Label timeLabel = new Label(timeOnly);
                timeLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #6b7280;");

                String statusColor = "Completed".equals(status) ? "#27ae60" : "#e67e00";
                Label statusLabel = new Label(status == null || status.isEmpty() ? "Pending" : status);
                statusLabel.setStyle("-fx-font-size: 9px; -fx-text-fill: white" + statusColor + ";");

                Button viewInfoBtn = new Button("Info");
                viewInfoBtn.setStyle(
                        "-fx-font-size: 9px; -fx-background-color: #f3f4f6;" +
                                "-fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 2 6;");

                final int finalId = rs.getInt("ID");
                viewInfoBtn.setOnAction(e -> showCalendarReservationInfo(finalId));
                entry.getChildren().addAll(typeTag, nameLabel, timeLabel, statusLabel, viewInfoBtn);
                calendarReservationList.getChildren().add(entry);
            }

            if (!found) {
                Label none = new Label("No reservations found for this date.");
                none.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 11px;");
                calendarReservationList.getChildren().add(none);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @FXML private void handlePrevMonth() {
        currentYearMonth = currentYearMonth.minusMonths(1);
        loadReservationDates();
        buildCalendar();
        calendarReservationList.getChildren().clear();
        selectedDateLabel.setText("Click a highlighted date to view reservations");
    }

    @FXML private void handleNextMonth() {
        currentYearMonth = currentYearMonth.plusMonths(1);
        loadReservationDates();
        buildCalendar();
        calendarReservationList.getChildren().clear();
        selectedDateLabel.setText("Click a highlighted date to view reservations");
    }

    private void showCalendarReservationInfo(int reservationId) {
        String sql = "SELECT * FROM Reservation WHERE ID = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, reservationId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                Stage infoStage = new Stage();
                infoStage.initModality(Modality.APPLICATION_MODAL);
                infoStage.setTitle("Reservation Info");
                infoStage.setResizable(false);

                String type = rs.getString("TYPE_OF_RESERVATION");
                StringBuilder sb = new StringBuilder();
                sb.append("Name        : ").append(rs.getString("NAME_OF_CLIENT")).append("\n");
                sb.append("Type        : ").append(type == null ? "N/A" : type).append("\n");
                sb.append("Date        : ").append(rs.getString("DATE")).append("\n");
                sb.append("Package     : ").append(
                        rs.getString("PACKAGE_NAME") == null || rs.getString("PACKAGE_NAME").isEmpty()
                                ? "Package " + rs.getInt("ORDER_PACKAGE")
                                : rs.getString("PACKAGE_NAME")).append("\n");
                if (!"Food".equals(type))
                    sb.append("Total Guests: ").append(rs.getInt("TOTAL_GUESTS")).append("\n");
                sb.append("Address     : ").append(rs.getString("ADDRESS")).append("\n");
                sb.append("Contact     : ").append(
                        rs.getString("CONTACT_NUMBER") == null ? "N/A" : rs.getString("CONTACT_NUMBER")).append("\n");
                sb.append("Payment     : ").append(
                        rs.getString("PAYMENT_METHOD") == null ? "N/A" : rs.getString("PAYMENT_METHOD")).append("\n");
                sb.append("Status      : ").append(
                        rs.getString("STATUS_OF_ORDER") == null ? "Pending" : rs.getString("STATUS_OF_ORDER")).append("\n");
                sb.append("Price       : ").append(
                        rs.getDouble("PRICE") <= 0 ? "Not set" : "₱" + String.format("%,.2f", rs.getDouble("PRICE"))).append("\n");
                // ── NEW: Payment Type info ──
                String payType = rs.getString("PAYMENT_TYPE");
                sb.append("Pay Type    : ").append(payType == null || payType.isEmpty() ? "Full" : payType).append("\n");
                sb.append("Amount Paid : ₱").append(String.format("%,.2f", rs.getDouble("AMOUNT_PAID"))).append("\n");
                double bal = rs.getDouble("BALANCE");
                sb.append("Balance     : ").append(bal <= 0 ? "None" : "₱" + String.format("%,.2f", bal)).append("\n");
                if ("Food".equals(type))
                    sb.append("Order       : ").append(
                            rs.getString("CUSTOM_ORDER") == null ? "N/A" : rs.getString("CUSTOM_ORDER")).append("\n");
                sb.append("Notes       : ").append(
                        rs.getString("NOTES") == null || rs.getString("NOTES").isEmpty()
                                ? "None" : rs.getString("NOTES"));

                Label infoLabel = new Label(sb.toString());
                infoLabel.setWrapText(true);
                infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 13; -fx-padding: 20;");

                Button closeBtn = new Button("Close");
                closeBtn.setOnAction(e -> infoStage.close());

                VBox layout = new VBox(15, infoLabel, closeBtn);
                layout.setStyle("-fx-padding: 20; -fx-alignment: center;");
                // Increased height slightly for new payment fields
                infoStage.setScene(new Scene(layout, 420, 430));
                infoStage.showAndWait();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ─────────────────────────────────────────────
    // STATS
    // ─────────────────────────────────────────────

    private void updateStats() {
        String orderSql = "SELECT COUNT(*) FROM orders WHERE DATE(order_date) = CURRENT_DATE";
        String resSql   = "SELECT COUNT(*) FROM Reservation WHERE " +
                "(STATUS_OF_ORDER != 'Completed' AND STATUS_OF_ORDER != 'Cancelled') " +
                "OR STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = ''";

        try (Connection conn = DatabaseConnection.getConnection()) {
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(orderSql)) {
                if (rs.next() && ordersCountLabel != null)
                    ordersCountLabel.setText(String.valueOf(rs.getInt(1)));
            }
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(resSql)) {
                if (rs.next() && reservationsCountLabel != null)
                    reservationsCountLabel.setText(String.valueOf(rs.getInt(1)));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ─────────────────────────────────────────────
    // ORDER MONITOR
    // ─────────────────────────────────────────────

    private void loadOrderMonitor() {
        if (orderMonitorList == null) return;
        orderMonitorList.getChildren().clear();

        List<Order> orders = getActiveOrders();
        if (orders.isEmpty()) {
            Label empty = new Label("No active orders.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
            orderMonitorList.getChildren().add(empty);
            return;
        }
        for (Order o : orders) orderMonitorList.getChildren().add(createOrderCard(o));
    }

    private List<Order> getActiveOrders() {
        List<Order> list = new ArrayList<>();
        String sql = "SELECT * FROM orders WHERE status = 'Pending' " +
                "OR DATE(order_date) = CURRENT_DATE ORDER BY order_date DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Order(
                        rs.getInt("id"),
                        rs.getString("customer_name"),
                        rs.getTimestamp("order_date").toLocalDateTime(),
                        rs.getDouble("total_amount"),
                        rs.getString("status"),
                        rs.getString("notes")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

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
        statusChip.setStyle(
                "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                        "-fx-background-radius: 20; -fx-background-color: " + chipBg + ";" +
                        "-fx-text-fill: " + chipFg + ";");
        headerRow.getChildren().addAll(orderIdLabel, statusChip);

        String customer = (o.getCustomerName() == null || o.getCustomerName().isBlank())
                ? "Unknown" : o.getCustomerName();
        Label customerLabel = new Label("👤 " + customer);
        customerLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #374151;");

        Label dateLabel = new Label("🕐 " + o.getOrderDate().format(fmt));
        dateLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label totalLabel = new Label(String.format("💰 ₱%.2f", o.getTotalAmount()));
        totalLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold; -fx-text-fill: #059669;");

        HBox buttons = new HBox(6);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button viewBtn = new Button("View Items");
        viewBtn.setStyle(
                "-fx-background-color: #000000; -fx-text-fill: white;" +
                        "-fx-font-size: 11px; -fx-padding: 5 10; -fx-background-radius: 7; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showOrderItemsWindow(o));

        Button completeBtn = new Button("✔ Complete");
        completeBtn.setStyle(
                "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10; -fx-background-radius: 7; -fx-cursor: hand;");

        Button cancelBtn = new Button("✖ Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: #ef4444; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 5 10; -fx-background-radius: 7; -fx-cursor: hand;");

        boolean isDone = "Completed".equals(o.getStatus()) || "Cancelled".equals(o.getStatus());
        if (isDone) { completeBtn.setDisable(true); cancelBtn.setDisable(true); }

        completeBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Completed");
            OrderDAO.deductInventoryByOrderId(o.getId());
            o.setStatus("Completed");
            statusChip.setText("Completed");
            statusChip.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                            "-fx-background-radius: 20; -fx-background-color: #dcfce7; -fx-text-fill: #166534;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        cancelBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Cancelled");
            o.setStatus("Cancelled");
            statusChip.setText("Cancelled");
            statusChip.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2 8;" +
                            "-fx-background-radius: 20; -fx-background-color: #fee2e2; -fx-text-fill: #991b1b;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        card.getChildren().addAll(headerRow, customerLabel, dateLabel, totalLabel, buttons);
        return card;
    }

    private void showOrderItemsWindow(Order o) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Order #" + o.getId() + " — Items");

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
                String line = String.format("%-20s x%-3d  ₱%.2f  →  ₱%.2f",
                        d.getFoodName(), d.getQuantity(), d.getPrice(), d.getSubtotal());
                Label item = new Label(line);
                item.setStyle("-fx-font-family: monospace; -fx-font-size: 12;");
                layout.getChildren().add(item);
            }
        }

        Label totalLine = new Label(String.format("%-28s ₱%.2f", "TOTAL:", o.getTotalAmount()));
        totalLine.setStyle("-fx-font-family: monospace; -fx-font-size: 13; " +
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

    @FXML
    private void handleRefreshOrders() {
        loadOrderMonitor();
        updateStats();
        loadReservationDates();
        buildCalendar();
    }

    // ─────────────────────────────────────────────
    // RESERVATION MONITOR
    // ─────────────────────────────────────────────

    private void loadReservations() {
        if (reservationList == null) return;
        reservationList.getChildren().clear();

        List<Reservation> reservations = getActiveReservations();
        if (reservations.isEmpty()) {
            Label empty = new Label("No active reservations.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
            reservationList.getChildren().add(empty);
            return;
        }
        for (Reservation r : reservations) reservationList.getChildren().add(createCard(r));
    }

    private void filterReservations(String keyword) {
        if (reservationList == null) return;
        reservationList.getChildren().clear();

        List<Reservation> reservations = getActiveReservations();
        if (!keyword.isEmpty()) {
            reservations.removeIf(r ->
                    r.name == null || !r.name.toLowerCase().contains(keyword.toLowerCase()));
        }

        if (reservations.isEmpty()) {
            Label empty = new Label(keyword.isEmpty()
                    ? "No active reservations."
                    : "No reservations found for \"" + keyword + "\"");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12;");
            reservationList.getChildren().add(empty);
            return;
        }
        for (Reservation r : reservations) reservationList.getChildren().add(createCard(r));
    }

    @FXML
    private void handleClearSearch() {
        reservationSearchField.clear();
        loadReservations();
    }

    private VBox createCard(Reservation r) {
        VBox card = new VBox(5);

        String borderLeft;
        String borderColor;

        if ("Event".equalsIgnoreCase(r.type)) {
            borderLeft = "#000000";
            borderColor = "#9ca3af";
        } else {
            borderLeft = "#22c55e";
            borderColor = "#bbf7d0";
        }

        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: " + borderColor + " " + borderColor + " " + borderColor + " " + borderLeft + ";" +
                        "-fx-border-width: 1 1 1 3; -fx-padding: 10 10 10 12;" +
                        "-fx-border-radius: 8; -fx-background-radius: 8;");

        String typeText = (r.type == null || r.type.isEmpty()) ? "UNKNOWN" : r.type.toUpperCase();

        String typeBg   = "EVENT".equals(typeText)
                ? "#000000"
                : "#22c55e";

        String typeFg = "#ffffff";

        Label typeLabel = new Label(typeText);
        typeLabel.setStyle(
                "-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 6;" +
                        "-fx-background-radius: 4; -fx-background-color: " + typeBg + ";" +
                        "-fx-text-fill: " + typeFg + ";");

        Label name = new Label("👤 " + r.name);
        name.setStyle("-fx-font-weight: bold; -fx-text-fill: black; -fx-font-size: 12;");

        Label date = new Label("📅 " + r.date);
        date.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label pkg = new Label("📦 " + (r.orderPackage > 0 ? "Package " + r.orderPackage : "—") +
                "  |  👥 " + r.totalGuests + " guests");
        pkg.setStyle("-fx-font-size: 11; -fx-text-fill: #6b7280;");

        Label address = new Label("📍 " + r.address);
        address.setStyle("-fx-font-size: 11; -fx-text-fill: #9ca3af;");

        String statusText = (r.status == null || r.status.isEmpty()) ? "Pending" : r.status;
        Label status = new Label("● " + statusText);
        String statusColor = "Completed".equals(r.status) ? "#16a34a"
                : "Cancelled".equals(r.status) ? "#dc2626" : "#d97706";
        status.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + statusColor + ";");


        String paymentType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;
        Label paymentLabel;
        if ("Down".equals(paymentType) && r.balance > 0) {
            paymentLabel = new Label(" Balance: ₱" + String.format("%,.2f", r.balance) + " remaining");
            paymentLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #d97706;");
        } else {
            paymentLabel = new Label(" Fully Paid");
            paymentLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        }

        HBox buttons = new HBox(8);
        buttons.setPadding(new javafx.geometry.Insets(6, 0, 0, 0));
        buttons.setAlignment(Pos.CENTER_LEFT);


        Button viewBtn = new Button("Info");
        viewBtn.setStyle(
                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                        "-fx-font-size: 12px; -fx-font-weight: bold;" +
                        "-fx-padding: 7 14; -fx-background-radius: 8; -fx-cursor: hand;");
        viewBtn.setOnAction(e -> showInfoWindow(r));


        Button completeBtn = new Button("✔");
        completeBtn.setStyle(
                "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 12px;" +
                        "-fx-padding: 7 14; -fx-background-radius: 8; -fx-cursor: hand;");


        Button cancelBtn = new Button("✖");
        cancelBtn.setStyle(
                "-fx-background-color: #ef4444; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 12px;" +
                        "-fx-padding: 7 14; -fx-background-radius: 8; -fx-cursor: hand;");

        if ("Completed".equals(r.status) || "Cancelled".equals(r.status)) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
        }

        completeBtn.setOnAction(e -> handleCompleteClick(r, status, paymentLabel, completeBtn, cancelBtn));
        cancelBtn.setOnAction(e -> markAsCancelled(r, status, cancelBtn, completeBtn));

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        // ── paymentLabel added here ──
        card.getChildren().addAll(typeLabel, name, date, pkg, address, status, paymentLabel, buttons);
        return card;

    }

    // ── Handle Complete button click ─────────────────────────────────
    private void handleCompleteClick(Reservation r, Label statusLabel, Label paymentLabel,
                                     Button completeBtn, Button cancelBtn) {

        String paymentType = (r.paymentType == null || r.paymentType.isEmpty()) ? "Full" : r.paymentType;

        // If Down payment with remaining balance → ask for payment amount first
        if ("Down".equals(paymentType) && r.balance > 0) {
            Stage payStage = new Stage();
            payStage.initModality(Modality.APPLICATION_MODAL);
            payStage.setTitle("Settle Remaining Balance");
            payStage.setResizable(false);

            Label title = new Label("Settle Remaining Balance");
            title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");

            Label info = new Label(
                    r.name + " remaining balance:\n₱" + String.format("%,.2f", r.balance));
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
            errorLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");

            Button confirmBtn = new Button("Confirm & Complete");
            confirmBtn.setPrefHeight(42);
            confirmBtn.setStyle(
                    "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                            "-fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 8 16;");
            confirmBtn.setOnAction(e -> {
                String text = amountField.getText().trim();
                if (text.isEmpty()) {
                    errorLabel.setText("Please enter an amount.");
                    return;
                }
                double entered;
                try {
                    entered = Double.parseDouble(text);
                } catch (NumberFormatException ex) {
                    errorLabel.setText("Please enter a valid number.");
                    return;
                }

                // Must match the remaining balance exactly
                if (Math.abs(entered - r.balance) > 0.001) {
                    errorLabel.setText(
                            "Amount must exactly match the balance: ₱" +
                                    String.format("%,.2f", r.balance));
                    return;
                }

                // ✅ Matches — update DB and mark as completed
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
            // Already fully paid → complete directly
            markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
        }
    }

    // ── Settle balance, update payment status, then complete ─────────
    private void settleBalanceAndComplete(Reservation r, Label statusLabel, Label paymentLabel,
                                          Button completeBtn, Button cancelBtn) {
        String sql = "UPDATE Reservation SET BALANCE = 0, AMOUNT_PAID = PRICE, " +
                "PAYMENT_TYPE = 'Full' WHERE ID = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, r.id);
            stmt.executeUpdate();

            r.amountPaid  = r.price;
            r.balance     = 0;
            r.paymentType = "Full";

            paymentLabel.setText("✅ Fully Paid");
            paymentLabel.setStyle(
                    "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");

        } catch (SQLException e) {
            e.printStackTrace();
            showError("Failed to update payment status.");
            return;
        }

        // Proceed to mark as completed (moves to history etc.)
        markAsCompleted(r, statusLabel, completeBtn, cancelBtn);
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
                        "Price       : " + (r.price <= 0 ? "Not set" : "₱" + String.format("%,.2f", r.price)) + "\n" +
                        "Pay Type    : " + payType + "\n" +
                        "Amount Paid : ₱" + String.format("%,.2f", r.amountPaid) + "\n" +
                        "Balance     : " + (r.balance <= 0 ? "None" : "₱" + String.format("%,.2f", r.balance));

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

    private void markAsCompleted(Reservation r, Label statusLabel,
                                 Button completeBtn, Button cancelBtn) {
        String updateSql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed' WHERE ID = ?";
        String insertSql = "INSERT INTO History_Of_Reservation " +
                "(NAME_OF_CLIENT, TYPE_OF_RESERVATION, DATE, ORDER_PACKAGE, TOTAL_GUESTS, " +
                "ADDRESS, STATUS_OF_ORDER, PRICE, COMPLETED_DATE) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'Completed', ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            PreparedStatement updateStmt = conn.prepareStatement(updateSql);
            updateStmt.setInt(1, r.id);
            updateStmt.executeUpdate();

            PreparedStatement insertStmt = conn.prepareStatement(insertSql);
            insertStmt.setString(1, r.name);
            insertStmt.setString(2, r.type);
            insertStmt.setString(3, r.date);
            insertStmt.setInt(4, r.orderPackage);
            insertStmt.setInt(5, r.totalGuests);
            insertStmt.setString(6, r.address);
            insertStmt.setDouble(7, r.price);
            insertStmt.setString(8, LocalDate.now().toString());
            insertStmt.executeUpdate();

            statusLabel.setText("● Completed");
            statusLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
            loadReservationDates();
            buildCalendar();

        } catch (SQLException e) {
            e.printStackTrace();
            showError("Failed to update reservation.");
        }
    }

    private void markAsCancelled(Reservation r, Label statusLabel,
                                 Button cancelBtn, Button completeBtn) {
        String sql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Cancelled' WHERE ID = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, r.id);
            stmt.executeUpdate();
            statusLabel.setText("● Cancelled");
            statusLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
            cancelBtn.setDisable(true);
            completeBtn.setDisable(true);
            updateStats();
            loadReservationDates();
            buildCalendar();
        } catch (SQLException e) {
            e.printStackTrace();
            showError("Failed to cancel reservation.");
        }
    }

    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    private List<Reservation> getActiveReservations() {
        List<Reservation> list = new ArrayList<>();
        String sql = "SELECT * FROM Reservation WHERE " +
                "(STATUS_OF_ORDER != 'Completed' OR STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '') " +
                "ORDER BY ID ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                Reservation r = new Reservation();
                r.id           = rs.getInt("ID");
                r.name         = rs.getString("NAME_OF_CLIENT");
                r.type         = rs.getString("TYPE_OF_RESERVATION");
                r.date         = rs.getString("DATE");
                r.orderPackage = rs.getInt("ORDER_PACKAGE");
                r.totalGuests  = rs.getInt("TOTAL_GUESTS");
                r.address      = rs.getString("ADDRESS");
                r.status       = rs.getString("STATUS_OF_ORDER");
                r.price        = rs.getDouble("PRICE");
                // ── NEW: read payment columns ──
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

    public static class Reservation {
        int id;
        String name, type, date, address, status;
        int orderPackage, totalGuests;
        double price;
        String paymentMethod, notes, contact, customOrder, completedDate, packageName;
        // NEW:
        String paymentType;
        double amountPaid, balance;
    }
}