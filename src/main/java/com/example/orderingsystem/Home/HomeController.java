package com.example.orderingsystem.Home;

import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Order.OrderDAO;
import com.example.orderingsystem.Order.OrderDetail;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class HomeController {

    // Reservation Monitor
    @FXML private VBox reservationList;

    // Orders Monitor
    @FXML private VBox orderMonitorList;

    // Stats labels
    @FXML private Label ordersCountLabel;
    @FXML private Label reservationsCountLabel;

    @FXML
    public void initialize() {
        loadReservations();
        loadOrderMonitor();
        updateStats();
    }

    // ─────────────────────────────────────────────
    // STATS
    // ─────────────────────────────────────────────

    private void updateStats() {
        // Count today's orders
        String orderSql = "SELECT COUNT(*) FROM orders WHERE DATE(order_date) = DATE('now')";
        String resSql = "SELECT COUNT(*) FROM Reservation WHERE (STATUS_OF_ORDER != 'Completed' OR STATUS_OF_ORDER IS NULL OR STATUS_OF_ORDER = '')";

        try (Connection conn = DatabaseConnection.getConnection()) {
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(orderSql)) {
                if (rs.next() && ordersCountLabel != null) {
                    ordersCountLabel.setText(String.valueOf(rs.getInt(1)));
                }
            }
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(resSql)) {
                if (rs.next() && reservationsCountLabel != null) {
                    reservationsCountLabel.setText(String.valueOf(rs.getInt(1)));
                }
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
            empty.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 12;");
            orderMonitorList.getChildren().add(empty);
            return;
        }

        for (Order o : orders) {
            orderMonitorList.getChildren().add(createOrderCard(o));
        }
    }

    private List<Order> getActiveOrders() {
        List<Order> list = new ArrayList<>();
        // Show Pending orders and also recently Completed/Cancelled (last 24h) for visibility
        String sql = "SELECT * FROM orders WHERE status = 'Pending' OR DATE(order_date) = DATE('now') ORDER BY order_date DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                // ✅ After — add the missing String field (e.g. table_number or customer_name)
                list.add(new Order(
                        rs.getInt("id"),
                        rs.getString("customer_name"),   // ← add whatever String field your Order class expects
                        rs.getTimestamp("order_date").toLocalDateTime(),
                        rs.getDouble("total_amount"),
                        rs.getString("status")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    private VBox createOrderCard(Order o) {
        VBox card = new VBox(5);
        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: #dddddd;" +
                        "-fx-border-width: 1;" +
                        "-fx-padding: 10;" +
                        "-fx-border-radius: 5;" +
                        "-fx-background-radius: 5;"
        );

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

        Label orderIdLabel = new Label("Order #" + o.getId());
        orderIdLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13;");

        // ✅ Customer name shown here
        String customer = (o.getCustomerName() == null || o.getCustomerName().isBlank())
                ? "Unknown" : o.getCustomerName();
        Label customerLabel = new Label("👤 " + customer);
        customerLabel.setStyle("-fx-font-size: 12; -fx-font-weight: bold;");

        Label dateLabel = new Label("🕐 " + o.getOrderDate().format(fmt));
        dateLabel.setStyle("-fx-font-size: 11;");

        Label totalLabel = new Label(String.format("💰 Total: $%.2f", o.getTotalAmount()));
        totalLabel.setStyle("-fx-font-size: 11;");

        Label statusLabel = new Label("Status: " + (o.getStatus() == null ? "Pending" : o.getStatus()));
        applyOrderStatusStyle(statusLabel, o.getStatus());

        HBox buttons = new HBox(8);

        Button viewBtn = new Button("View Items");
        viewBtn.setOnAction(e -> showOrderItemsWindow(o));

        Button completeBtn = new Button("✔ Complete");
        completeBtn.setStyle(
                "-fx-background-color: #2ecc71;" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 5 10;"
        );

        Button cancelBtn = new Button("✖ Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: #e74c3c;" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 5 10;"
        );

        boolean isDone = "Completed".equals(o.getStatus()) || "Cancelled".equals(o.getStatus());
        if (isDone) {
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
        }

        completeBtn.setOnAction(e -> {
            System.out.println("[COMPLETE] Button pressed for order ID: " + o.getId());

            OrderDAO.updateOrderStatus(o.getId(), "Completed");
            System.out.println("[COMPLETE] Status updated to Completed");

            System.out.println("[COMPLETE] Calling deductInventoryByOrderId...");
            OrderDAO.deductInventoryByOrderId(o.getId());
            System.out.println("[COMPLETE] deductInventoryByOrderId finished");

            o.setStatus("Completed");
            statusLabel.setText("Status: Completed");
            applyOrderStatusStyle(statusLabel, "Completed");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        cancelBtn.setOnAction(e -> {
            OrderDAO.updateOrderStatus(o.getId(), "Cancelled");
            o.setStatus("Cancelled");
            statusLabel.setText("Status: Cancelled");
            applyOrderStatusStyle(statusLabel, "Cancelled");
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            updateStats();
        });

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        // ✅ customerLabel added to card
        card.getChildren().addAll(orderIdLabel, customerLabel, dateLabel, totalLabel, statusLabel, buttons);
        return card;
    }

    private void applyOrderStatusStyle(Label statusLabel, String status) {
        if ("Completed".equals(status)) {
            statusLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #27ae60; -fx-font-weight: bold;");
        } else if ("Cancelled".equals(status)) {
            statusLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
        } else {
            statusLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #e67e00; -fx-font-weight: bold;");
        }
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
                String line = String.format("%-20s x%-3d  $%.2f  →  $%.2f",
                        d.getFoodName(), d.getQuantity(), d.getPrice(), d.getSubtotal());
                Label item = new Label(line);
                item.setStyle("-fx-font-family: monospace; -fx-font-size: 12;");
                layout.getChildren().add(item);
            }
        }

        Label totalLine = new Label(String.format("%-28s $%.2f", "TOTAL:", o.getTotalAmount()));
        totalLine.setStyle("-fx-font-family: monospace; -fx-font-size: 13; -fx-font-weight: bold; -fx-padding: 6 0 0 0;");
        layout.getChildren().add(new Separator());
        layout.getChildren().add(totalLine);

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> stage.close());
        layout.getChildren().add(closeBtn);

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        Scene scene = new Scene(scroll, 420, 320);
        stage.setScene(scene);
        stage.showAndWait();
    }

    @FXML
    private void handleRefreshOrders() {
        loadOrderMonitor();
        updateStats();
    }

    // ─────────────────────────────────────────────
    // RESERVATION MONITOR (unchanged)
    // ─────────────────────────────────────────────

    private void loadReservations() {
        if (reservationList == null) return;
        reservationList.getChildren().clear();

        List<Reservation> reservations = getActiveReservations();

        if (reservations.isEmpty()) {
            Label empty = new Label("No active reservations.");
            empty.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 12;");
            reservationList.getChildren().add(empty);
            return;
        }

        for (Reservation r : reservations) {
            reservationList.getChildren().add(createCard(r));
        }
    }

    private VBox createCard(Reservation r) {
        VBox card = new VBox(5);
        card.setStyle(
                "-fx-background-color: #ffffff;" +
                        "-fx-border-color: #dddddd;" +
                        "-fx-border-width: 1;" +
                        "-fx-padding: 10;" +
                        "-fx-border-radius: 5;" +
                        "-fx-background-radius: 5;"
        );

        String typeText = (r.type == null || r.type.isEmpty()) ? "UNKNOWN" : r.type.toUpperCase();
        Label typeLabel = new Label("[ " + typeText + " ]");
        typeLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 11;");

        Label name = new Label("👤 " + r.name);
        name.setStyle("-fx-font-weight: bold; -fx-font-size: 13;");

        Label date = new Label("📅 " + r.date);
        date.setStyle("-fx-font-size: 11;");

        Label pkg = new Label("📦 Package " + r.orderPackage + "  |  👥 " + r.totalGuests + " guests");
        pkg.setStyle("-fx-font-size: 11;");

        Label address = new Label("📍 " + r.address);
        address.setStyle("-fx-font-size: 11; -fx-text-fill: #555555;");

        Label status = new Label("Status: " + (r.status == null || r.status.isEmpty() ? "Pending" : r.status));
        status.setStyle("-fx-font-size: 11; -fx-text-fill: #e67e00; -fx-font-weight: bold;");

        HBox buttons = new HBox(8);

        Button viewBtn = new Button("View Info");
        viewBtn.setOnAction(e -> showInfoWindow(r));

        Button completeBtn = new Button("✔ Completed");
        completeBtn.setStyle(
                "-fx-background-color: #2ecc71;" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 5 10;"
        );
        completeBtn.setOnAction(e -> markAsCompleted(r, status, completeBtn));

        if ("Completed".equals(r.status)) {
            completeBtn.setDisable(true);
            status.setText("Status: Completed");
            status.setStyle("-fx-font-size: 11; -fx-text-fill: #27ae60; -fx-font-weight: bold;");
        }

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: #e74c3c;" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 5 10;"
        );
        cancelBtn.setOnAction(e -> markAsCancelled(r, status, cancelBtn, completeBtn));

        if ("Completed".equals(r.status)) {
            cancelBtn.setDisable(true);
        }

        buttons.getChildren().addAll(viewBtn, completeBtn, cancelBtn);
        card.getChildren().addAll(typeLabel, name, date, pkg, address, status, buttons);
        return card;
    }

    private void showInfoWindow(Reservation r) {
        Stage infoStage = new Stage();
        infoStage.initModality(Modality.APPLICATION_MODAL);
        infoStage.setTitle("Reservation Info");

        String info =
                "Name        : " + r.name + "\n" +
                        "Type        : " + (r.type == null ? "N/A" : r.type) + "\n" +
                        "Date        : " + r.date + "\n" +
                        "Package     : " + r.orderPackage + "\n" +
                        "Total Guests: " + r.totalGuests + "\n" +
                        "Address     : " + r.address + "\n" +
                        "Status      : " + (r.status == null || r.status.isEmpty() ? "Pending" : r.status) + "\n" +
                        "Price       : " + (r.price <= 0 ? "Not set" : r.price);

        Label infoLabel = new Label(info);
        infoLabel.setStyle("-fx-font-family: monospace; -fx-font-size: 13; -fx-padding: 20;");

        Button closeBtn = new Button("Close");
        closeBtn.setOnAction(e -> infoStage.close());

        VBox layout = new VBox(15, infoLabel, closeBtn);
        layout.setStyle("-fx-padding: 20; -fx-alignment: center;");

        Scene scene = new Scene(layout, 350, 280);
        infoStage.setScene(scene);
        infoStage.showAndWait();
    }

    private void markAsCompleted(Reservation r, Label statusLabel, Button completeBtn) {
        String updateSql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Completed' WHERE ID = ?";
        String insertSql = "INSERT INTO History_Of_Reservation " +
                "(NAME_OF_CLIENT, TYPE_OF_RESERVATION, DATE, ORDER_PACKAGE, TOTAL_GUESTS, ADDRESS, STATUS_OF_ORDER, PRICE, COMPLETED_DATE) " +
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

            statusLabel.setText("Status: Completed");
            statusLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #27ae60; -fx-font-weight: bold;");
            completeBtn.setDisable(true);
            updateStats();

        } catch (SQLException e) {
            e.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText(null);
            alert.setContentText("Failed to update reservation.");
            alert.showAndWait();
        }
    }

    private void markAsCancelled(Reservation r, Label statusLabel, Button cancelBtn, Button completeBtn) {
        String sql = "UPDATE Reservation SET STATUS_OF_ORDER = 'Cancelled' WHERE ID = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, r.id);
            stmt.executeUpdate();

            statusLabel.setText("Status: Cancelled");
            statusLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
            cancelBtn.setDisable(true);
            completeBtn.setDisable(true);
            updateStats();

        } catch (SQLException e) {
            e.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText(null);
            alert.setContentText("Failed to cancel reservation.");
            alert.showAndWait();
        }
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
                r.id = rs.getInt("ID");
                r.name = rs.getString("NAME_OF_CLIENT");
                r.type = rs.getString("TYPE_OF_RESERVATION");
                r.date = rs.getString("DATE");
                r.orderPackage = rs.getInt("ORDER_PACKAGE");
                r.totalGuests = rs.getInt("TOTAL_GUESTS");
                r.address = rs.getString("ADDRESS");
                r.status = rs.getString("STATUS_OF_ORDER");
                r.price = rs.getDouble("PRICE");
                list.add(r);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    @FXML
    private void handleShowHistory() {
        Stage historyStage = new Stage();
        historyStage.initModality(Modality.APPLICATION_MODAL);
        historyStage.setTitle("History of Reservations");

        DatePicker datePicker = new DatePicker();
        datePicker.setPromptText("Filter by date (optional)");

        TextField nameSearch = new TextField();
        nameSearch.setPromptText("Search by customer name (optional)");
        nameSearch.setPrefHeight(36);

        Button searchBtn = new Button("Search");
        searchBtn.setPrefHeight(36);

        Button clearFilterBtn = new Button("Clear Filters");
        clearFilterBtn.setPrefHeight(36);

        VBox resultList = new VBox(8);
        ScrollPane scroll = new ScrollPane(resultList);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(400);

        // Load all completed reservations immediately on open
        loadHistoryResults(resultList, null, null);

        // Search button
        searchBtn.setOnAction(e -> {
            String selectedDate = datePicker.getValue() != null
                    ? datePicker.getValue().toString() : null;
            String nameFilter = nameSearch.getText().trim();
            loadHistoryResults(resultList, selectedDate, nameFilter);
        });

        // Clear filters button
        clearFilterBtn.setOnAction(e -> {
            datePicker.setValue(null);
            nameSearch.clear();
            loadHistoryResults(resultList, null, null);
        });

        HBox searchRow = new HBox(8, datePicker, nameSearch, searchBtn, clearFilterBtn);
        searchRow.setStyle("-fx-padding: 10; -fx-alignment: center-left;");

        VBox fullLayout = new VBox(10, searchRow, scroll);
        fullLayout.setStyle("-fx-padding: 10;");

        Scene scene = new Scene(fullLayout, 620, 550);
        historyStage.setScene(scene);
        historyStage.showAndWait();
    }

    private void loadHistoryResults(VBox resultList, String date, String name) {
        resultList.getChildren().clear();

        List<Reservation> history = getHistoryFiltered(date, name);

        if (history.isEmpty()) {
            Label none = new Label("No reservations found.");
            none.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 12;");
            resultList.getChildren().add(none);
            return;
        }

        for (Reservation r : history) {
            String info =
                    "[ " + (r.type == null ? "N/A" : r.type.toUpperCase()) + " ]  " +
                            r.name + "  |  " + r.date +
                            "  |  " + (r.packageName == null || r.packageName.isEmpty()
                            ? "Package " + r.orderPackage : r.packageName) + "\n" +
                            "📍 " + r.address + "  |  " +
                            "💳 " + (r.paymentMethod == null || r.paymentMethod.isEmpty()
                            ? "N/A" : r.paymentMethod) +
                            "  |  ₱" + r.price + "\n" +
                            "✅ Completed: " + r.completedDate;

            Label entry = new Label(info);
            entry.setStyle("-fx-font-size: 11; -fx-padding: 8; " +
                    "-fx-border-color: #dddddd; -fx-border-width: 1; " +
                    "-fx-background-color: #ffffff;");
            entry.setWrapText(true);
            resultList.getChildren().add(entry);
        }
    }

    private List<Reservation> getHistoryFiltered(String date, String name) {
        List<Reservation> list = new ArrayList<>();

        StringBuilder sqlBuilder = new StringBuilder(
                "SELECT * FROM History_Of_Reservation WHERE 1=1");

        if (date != null && !date.isEmpty()) {
            sqlBuilder.append(" AND COMPLETED_DATE = ?");
        }
        if (name != null && !name.isEmpty()) {
            sqlBuilder.append(" AND LOWER(NAME_OF_CLIENT) LIKE LOWER(?)");
        }
        sqlBuilder.append(" ORDER BY rowid ASC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sqlBuilder.toString())) {

            int paramIndex = 1;
            if (date != null && !date.isEmpty()) {
                stmt.setString(paramIndex++, date);
            }
            if (name != null && !name.isEmpty()) {
                stmt.setString(paramIndex++, "%" + name + "%");
            }

            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                Reservation r = new Reservation();
                r.name = rs.getString("NAME_OF_CLIENT");
                r.type = rs.getString("TYPE_OF_RESERVATION");
                r.date = rs.getString("DATE");
                r.orderPackage = rs.getInt("ORDER_PACKAGE");
                r.totalGuests = rs.getInt("TOTAL_GUESTS");
                r.address = rs.getString("ADDRESS");
                r.status = rs.getString("STATUS_OF_ORDER");
                r.price = rs.getDouble("PRICE");
                r.paymentMethod = rs.getString("PAYMENT_METHOD");
                r.notes = rs.getString("NOTES");
                r.packageName = rs.getString("PACKAGE_NAME");
                r.contact = rs.getString("CONTACT_NUMBER");
                r.customOrder = rs.getString("CUSTOM_ORDER");
                r.completedDate = rs.getString("COMPLETED_DATE");
                list.add(r);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }
    public static class Reservation {
        int id;
        String name;
        String type;
        String date;
        int orderPackage;
        String packageName;
        int totalGuests;
        String address;
        String status;
        double price;
        String paymentMethod;
        String notes;
        String contact;
        String customOrder;
        String completedDate;
    }
}