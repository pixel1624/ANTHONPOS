package com.example.orderingsystem.Management;

import com.example.orderingsystem.AddFood.FoodPageController;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.MenuManagement.Category;
import com.example.orderingsystem.MenuManagement.CategoryDAO;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Order.OrderDAO;
import com.example.orderingsystem.Order.OrderDetail;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.sql.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public class ManagementController {

    // ── Menu Management ───────────────────────────────────────────────────────
    @FXML private ListView<Category> categoryList;
    @FXML private Label statusLabel;
    private final ObservableList<Category> categories = FXCollections.observableArrayList();

    // ── Order History ─────────────────────────────────────────────────────────
    @FXML private TableView<Order>            ordersTable;
    @FXML private TableColumn<Order, Integer> orderIdCol;
    @FXML private TableColumn<Order, String>  orderCustomerCol;
    @FXML private TableColumn<Order, String>  orderDateCol;
    @FXML private TableColumn<Order, Double>  orderTotalCol;
    @FXML private TableColumn<Order, String>  orderPaymentCol;
    @FXML private TableColumn<Order, String>  orderReceivedCol;
    @FXML private TableColumn<Order, String>  orderChangeCol;
    @FXML private TableColumn<Order, String>  orderNotesCol;
    @FXML private TableColumn<Order, String>  orderStatusCol;
    @FXML private TableColumn<Order, Void>    orderActionsCol;

    @FXML private TableView<OrderDetail>            detailsTable;
    @FXML private TableColumn<OrderDetail, String>  detailNameCol;
    @FXML private TableColumn<OrderDetail, Integer> detailQtyCol;
    @FXML private TableColumn<OrderDetail, Double>  detailPriceCol;
    @FXML private TableColumn<OrderDetail, Double>  detailSubtotalCol;

    @FXML private Label selectedOrderLabel;

    private final ObservableList<Order>       orders  = FXCollections.observableArrayList();
    private final ObservableList<OrderDetail> details = FXCollections.observableArrayList();

    // ── Reservation History ───────────────────────────────────────────────────
    @FXML private TableView<ResHistoryRow>            resHistTable;
    @FXML private TableColumn<ResHistoryRow, String>  rhNameCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhTypeCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhDateCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhPackageCol;
    @FXML private TableColumn<ResHistoryRow, Integer> rhGuestsCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhAddressCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhPaymentCol;
    @FXML private TableColumn<ResHistoryRow, Double>  rhPriceCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhStatusCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhCompletedCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhNotesCol;

    @FXML private TextField        rhSearchName;
    @FXML private DatePicker       rhDatePicker;
    @FXML private ComboBox<String> rhTypeFilter;

    private final ObservableList<ResHistoryRow> resHistRows = FXCollections.observableArrayList();

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // ─────────────────────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        setupMenuManagement();
        setupOrdersTable();
        setupDetailsTable();
        loadAllOrders();
        setupResHistoryTable();
        loadResHistory(null, null, null);

        ordersTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> { if (newVal != null) loadOrderDetails(newVal); });
    }

    // ══════════════════════════════════════════════════════════════════════════
    // MENU MANAGEMENT
    // ══════════════════════════════════════════════════════════════════════════

    private void setupMenuManagement() {
        categoryList.setItems(categories);
        loadCategories();
        categoryList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                Category selected = categoryList.getSelectionModel().getSelectedItem();
                if (selected != null) openFoodPage(selected);
            }
        });
    }

    private void loadCategories() {
        categories.clear();
        categories.addAll(CategoryDAO.getAllCategories());
        setStatus(categories.size() + " categor" +
                (categories.size() == 1 ? "y" : "ies") + " loaded.");
    }

    @FXML private void handleAddCategory() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Add Category");
        dialog.setHeaderText("Create a new menu category");
        dialog.setContentText("Category name:");
        dialog.showAndWait().ifPresent(name -> {
            name = name.trim();
            if (!name.isEmpty()) {
                CategoryDAO.addCategory(name);
                loadCategories();
                setStatus("Category \"" + name + "\" added.");
            }
        });
    }

    @FXML private void handleRenameCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) { showWarning("No Selection", "Please select a category to rename."); return; }
        TextInputDialog dialog = new TextInputDialog(selected.getName());
        dialog.setTitle("Rename Category");
        dialog.setHeaderText("Rename \"" + selected.getName() + "\"");
        dialog.setContentText("New name:");
        dialog.showAndWait().ifPresent(newName -> {
            newName = newName.trim();
            if (!newName.isEmpty() && !newName.equals(selected.getName())) {
                CategoryDAO.renameCategory(selected.getId(), newName);
                loadCategories();
                setStatus("Category renamed to \"" + newName + "\".");
            }
        });
    }

    @FXML private void handleDeleteCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) { showWarning("No Selection", "Please select a category to delete."); return; }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Category");
        confirm.setHeaderText("Delete \"" + selected.getName() + "\"?");
        confirm.setContentText(
                "This will permanently delete the category AND all food items inside it.\n" +
                        "This action cannot be undone.");
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            CategoryDAO.deleteCategory(selected.getId());
            loadCategories();
            setStatus("Category \"" + selected.getName() + "\" and its foods deleted.");
        }
    }

    private void openFoodPage(Category category) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/orderingsystem/AddFood/FoodPage.fxml"));
            Stage stage = new Stage();
            stage.setScene(new Scene(loader.load()));
            stage.setTitle("Foods — " + category.getName());
            FoodPageController controller = loader.getController();
            controller.setCategory(category);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Cannot open Food Page.").show();
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // ORDER HISTORY
    // ══════════════════════════════════════════════════════════════════════════

    private void setupOrdersTable() {
        ordersTable.setItems(orders);
        ordersTable.setPlaceholder(new Label("No orders found."));

        orderIdCol.setCellValueFactory(data ->
                new SimpleIntegerProperty(data.getValue().getId()).asObject());
        orderCustomerCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getCustomerName())));
        orderDateCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getOrderDate().format(FORMATTER)));

        orderTotalCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getTotalAmount()).asObject());
        orderTotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
            }
        });

        orderPaymentCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getPaymentMethod())));
        orderPaymentCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText(null); setStyle(""); return; }
                setText(v);
                String color = "GCash".equalsIgnoreCase(v) ? "#06b6d4" : "#a78bfa";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });

        orderReceivedCol.setCellValueFactory(data -> {
            String ref = nullToEmpty(data.getValue().getPaymentReference());
            return new SimpleStringProperty(parseReceived(ref));
        });
        orderReceivedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #e2e8f0;");
            }
        });

        orderChangeCol.setCellValueFactory(data -> {
            String ref = nullToEmpty(data.getValue().getPaymentReference());
            return new SimpleStringProperty(parseChange(ref));
        });
        orderChangeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
            }
        });

        orderNotesCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getNotes())));
        orderNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #e2e8f0;");
            }
        });

        orderStatusCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getStatus()));
        orderStatusCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) { setText(null); setStyle(""); return; }
                setText(status);
                switch (status) {
                    case "Completed" -> setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
                    case "Cancelled" -> setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                    default          -> setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
                }
            }
        });

        orderActionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button completeBtn = new Button("Complete");
            private final Button cancelBtn   = new Button("Cancel");
            private final Button deleteBtn   = new Button("Delete");
            private final HBox   box         = new HBox(5, completeBtn, cancelBtn, deleteBtn);
            {
                box.setAlignment(Pos.CENTER);
                completeBtn.setStyle(
                        "-fx-background-color:#22c55e;-fx-text-fill:white;" +
                                "-fx-font-size:11px;-fx-background-radius:5;-fx-cursor:hand;-fx-padding:5 8;");
                cancelBtn.setStyle(
                        "-fx-background-color:#f59e0b;-fx-text-fill:white;" +
                                "-fx-font-size:11px;-fx-background-radius:5;-fx-cursor:hand;-fx-padding:5 8;");
                deleteBtn.setStyle(
                        "-fx-background-color:#ef4444;-fx-text-fill:white;" +
                                "-fx-font-size:11px;-fx-background-radius:5;-fx-cursor:hand;-fx-padding:5 8;");

                completeBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    if ("Completed".equals(order.getStatus())) return;
                    OrderDAO.updateOrderStatus(order.getId(), "Completed");
                    OrderDAO.deductInventoryByOrderId(order.getId());
                    List<String> lowStock = OrderDAO.getLowStockWarningsByOrderId(order.getId());
                    order.setStatus("Completed");
                    getTableView().refresh();
                    if (!lowStock.isEmpty()) {
                        StringBuilder warn = new StringBuilder(
                                "The following ingredients are running low:\n\n");
                        for (String name : lowStock) warn.append("  - ").append(name).append("\n");
                        warn.append("\nPlease restock before the next order.");
                        Alert a = new Alert(Alert.AlertType.WARNING);
                        a.setTitle("Low Stock Warning");
                        a.setHeaderText("Stock alert for " + lowStock.size() + " ingredient(s)");
                        a.setContentText(warn.toString());
                        a.getDialogPane().setMinWidth(420);
                        a.show();
                    }
                });
                cancelBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    OrderDAO.updateOrderStatus(order.getId(), "Cancelled");
                    order.setStatus("Cancelled");
                    getTableView().refresh();
                });
                deleteBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                            "Delete Order #" + order.getId() + "?", ButtonType.YES, ButtonType.NO);
                    confirm.showAndWait().ifPresent(r -> {
                        if (r == ButtonType.YES) {
                            OrderDAO.deleteOrder(order.getId());
                            orders.remove(order);
                            details.clear();
                            selectedOrderLabel.setText("Select an order above to view its items");
                        }
                    });
                });
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void setupDetailsTable() {
        detailsTable.setItems(details);
        detailsTable.setPlaceholder(new Label("Select an order to view its items."));

        detailNameCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getFoodName()));
        detailQtyCol.setCellValueFactory(data ->
                new SimpleIntegerProperty(data.getValue().getQuantity()).asObject());
        detailPriceCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getPrice()).asObject());
        detailPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
            }
        });
        detailSubtotalCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getSubtotal()).asObject());
        detailSubtotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
            }
        });
    }

    private void loadAllOrders() { orders.setAll(OrderDAO.getAllOrders()); }

    private void loadOrderDetails(Order order) {
        selectedOrderLabel.setText(
                "Order #" + order.getId() +
                        "  -  " + nullToEmpty(order.getCustomerName()) +
                        "  -  " + order.getOrderDate().format(FORMATTER) +
                        "  -  P" + String.format("%.2f", order.getTotalAmount()) +
                        (order.getPaymentMethod() != null ? "  -  " + order.getPaymentMethod() : ""));
        details.setAll(OrderDAO.getOrderDetails(order.getId()));
    }

    @FXML private void handleRefresh() {
        loadAllOrders();
        details.clear();
        selectedOrderLabel.setText("Select an order above to view its items");
    }

    // ══════════════════════════════════════════════════════════════════════════
    // RESERVATION HISTORY TAB
    // ══════════════════════════════════════════════════════════════════════════

    private void setupResHistoryTable() {
        resHistTable.setItems(resHistRows);
        resHistTable.setPlaceholder(new Label("No reservation history found."));

        rhNameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name));

        rhTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().type));
        rhTypeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                String color = "Event".equalsIgnoreCase(v) ? "#a78bfa" : "#34d399";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });

        rhDateCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().date));
        rhPackageCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().packageDisplay));
        rhGuestsCol.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().totalGuests).asObject());
        rhAddressCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().address));

        rhPaymentCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentMethod));
        rhPaymentCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                String color = "GCash".equalsIgnoreCase(v) ? "#06b6d4" : "#a78bfa";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });

        rhPriceCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().price).asObject());
        rhPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                setText(v <= 0 ? "—" : String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
            }
        });

        rhStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status));
        rhStatusCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                String color = "Completed".equals(v) ? "#22c55e"
                        : "Cancelled".equals(v) ? "#ef4444" : "#f59e0b";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });

        rhCompletedCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().completedDate));
        rhCompletedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #22c55e;");
            }
        });

        rhNotesCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().notes));
        rhNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #e2e8f0;");
            }
        });

        if (rhTypeFilter != null) {
            rhTypeFilter.getItems().addAll("All", "Event", "Food");
            rhTypeFilter.setValue("All");
        }
    }

    @FXML
    private void handleResHistSearch() {
        String name = rhSearchName != null ? rhSearchName.getText().trim() : null;
        String date = (rhDatePicker != null && rhDatePicker.getValue() != null)
                ? rhDatePicker.getValue().toString() : null;
        String type = (rhTypeFilter != null && !"All".equals(rhTypeFilter.getValue()))
                ? rhTypeFilter.getValue() : null;
        loadResHistory(name, date, type);
    }

    @FXML
    private void handleResHistClear() {
        if (rhSearchName != null) rhSearchName.clear();
        if (rhDatePicker != null) rhDatePicker.setValue(null);
        if (rhTypeFilter != null) rhTypeFilter.setValue("All");
        loadResHistory(null, null, null);
    }

    // FIX 1: Table name lowercase, column names lowercase, ORDER BY id instead of rowid
    private void loadResHistory(String name, String date, String type) {
        resHistRows.clear();

        // FIX 1: Use lowercase table name (PostgreSQL folds identifiers to lowercase)
        // FIX 2: Use lowercase column references in WHERE clause
        // FIX 3: ORDER BY id DESC — PostgreSQL has no rowid
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM history_of_reservation WHERE 1=1");
        if (name != null && !name.isEmpty())
            sql.append(" AND LOWER(name_of_client) LIKE LOWER(?)");
        if (date != null && !date.isEmpty())
            sql.append(" AND completed_date = ?");
        if (type != null && !type.isEmpty())
            sql.append(" AND LOWER(type_of_reservation) = LOWER(?)");
        sql.append(" ORDER BY id DESC");   // <-- FIX 3: was "rowid DESC" (SQLite only)

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {

            int idx = 1;
            if (name != null && !name.isEmpty()) stmt.setString(idx++, "%" + name + "%");
            if (date != null && !date.isEmpty()) stmt.setString(idx++, date);
            if (type != null && !type.isEmpty()) stmt.setString(idx++, type);

            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                ResHistoryRow row = new ResHistoryRow();

                // FIX 4: All column names must be LOWERCASE to match PostgreSQL metadata
                row.name          = nullToEmpty(rs.getString("name_of_client"));
                row.type          = nullToEmpty(rs.getString("type_of_reservation"));
                row.date          = nullToEmpty(rs.getString("date"));
                row.totalGuests   = rs.getInt("total_guests");
                row.address       = nullToEmpty(rs.getString("address"));
                row.status        = nullToEmpty(rs.getString("status_of_order"));
                row.price         = rs.getDouble("price");
                row.paymentMethod = nullToEmpty(rs.getString("payment_method"));
                row.notes         = nullToEmpty(rs.getString("notes"));
                row.completedDate = nullToEmpty(rs.getString("completed_date"));

                String pkgName = rs.getString("package_name");
                int    pkgNum  = rs.getInt("order_package");
                row.packageDisplay = (pkgName != null && !pkgName.isBlank())
                        ? pkgName : (pkgNum > 0 ? "Package " + pkgNum : "—");

                resHistRows.add(row);
            }

        } catch (SQLException e) {
            // FIX 5: Print a more informative error so you can debug future issues
            System.err.println("[loadResHistory] SQL ERROR: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ── Parsing helpers ───────────────────────────────────────────────────────

    private String parseReceived(String ref) {
        if (ref == null || ref.isBlank()) return "";
        try {
            if (ref.contains("Received:") && ref.contains("|"))
                return ref.substring(ref.indexOf("Received:") + 9, ref.indexOf("|")).trim();
        } catch (Exception ignored) {}
        return "";
    }

    private String parseChange(String ref) {
        if (ref == null || ref.isBlank()) return "";
        try {
            if (ref.contains("Change:"))
                return ref.substring(ref.indexOf("Change:") + 7).trim();
        } catch (Exception ignored) {}
        return "";
    }

    // ── General helpers ───────────────────────────────────────────────────────

    private String nullToEmpty(String s) { return s == null ? "" : s; }

    private void setStatus(String message) {
        if (statusLabel != null) statusLabel.setText(message);
    }

    private void showWarning(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // ── Inner row class ───────────────────────────────────────────────────────

    public static class ResHistoryRow {
        public String name, type, date, packageDisplay, address,
                status, paymentMethod, notes, completedDate;
        public int    totalGuests;
        public double price;
    }
}
