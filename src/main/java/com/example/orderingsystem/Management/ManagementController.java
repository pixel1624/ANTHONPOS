package com.example.orderingsystem.Management;

import com.example.orderingsystem.AddFood.FoodPageController;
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
import javafx.stage.Stage;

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
    @FXML private TableColumn<Order, String>  orderReceivedCol;   // parsed from paymentReference
    @FXML private TableColumn<Order, String>  orderChangeCol;     // parsed from paymentReference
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

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // ─────────────────────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        setupMenuManagement();
        setupOrdersTable();
        setupDetailsTable();
        loadAllOrders();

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

    @FXML
    private void handleAddCategory() {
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

    @FXML
    private void handleRenameCategory() {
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

    @FXML
    private void handleDeleteCategory() {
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

        // ── # ────────────────────────────────────────────────────────────────
        orderIdCol.setCellValueFactory(data ->
                new SimpleIntegerProperty(data.getValue().getId()).asObject());

        // ── Customer ─────────────────────────────────────────────────────────
        orderCustomerCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getCustomerName())));

        // ── Date ─────────────────────────────────────────────────────────────
        orderDateCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getOrderDate().format(FORMATTER)));

        // ── Total ────────────────────────────────────────────────────────────
        orderTotalCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getTotalAmount()).asObject());
        orderTotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
            }
        });

        // ── Payment Method ────────────────────────────────────────────────────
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

        // ── Received — parsed from payment_reference ──────────────────────────
        // payment_reference format for Cash: "Received: ₱X.XX | Change: ₱Y.YY"
        // For GCash it's the ref number, so Received/Change show blank.
        orderReceivedCol.setCellValueFactory(data -> {
            String ref = nullToEmpty(data.getValue().getPaymentReference());
            String received = parseReceived(ref);
            return new SimpleStringProperty(received);
        });
        orderReceivedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #e2e8f0;");
            }
        });

        // ── Change — parsed from payment_reference ────────────────────────────
        orderChangeCol.setCellValueFactory(data -> {
            String ref = nullToEmpty(data.getValue().getPaymentReference());
            String change = parseChange(ref);
            return new SimpleStringProperty(change);
        });
        orderChangeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
            }
        });

        // ── Notes ─────────────────────────────────────────────────────────────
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

        // ── Status ────────────────────────────────────────────────────────────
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

        // ── Actions ───────────────────────────────────────────────────────────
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
                        for (String name : lowStock) warn.append("  ⚠  ").append(name).append("\n");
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
                            "Delete Order #" + order.getId() + "?",
                            ButtonType.YES, ButtonType.NO);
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

    private void loadAllOrders() {
        orders.setAll(OrderDAO.getAllOrders());
    }

    private void loadOrderDetails(Order order) {
        selectedOrderLabel.setText(
                "Order #" + order.getId() +
                        "  ·  " + nullToEmpty(order.getCustomerName()) +
                        "  ·  " + order.getOrderDate().format(FORMATTER) +
                        "  ·  ₱" + String.format("%.2f", order.getTotalAmount()) +
                        (order.getPaymentMethod() != null ? "  ·  " + order.getPaymentMethod() : ""));
        details.setAll(OrderDAO.getOrderDetails(order.getId()));
    }

    @FXML
    private void handleRefresh() {
        loadAllOrders();
        details.clear();
        selectedOrderLabel.setText("Select an order above to view its items");
    }

    // ── Parsing helpers ───────────────────────────────────────────────────────
    // payment_reference for Cash is stored as:
    //   "Received: ₱500.00 | Change: ₱50.00"
    // We parse that string to fill the two columns.

    private String parseReceived(String ref) {
        if (ref == null || ref.isBlank()) return "";
        // Matches "Received: ₱NNN.NN"
        try {
            if (ref.contains("Received:") && ref.contains("|")) {
                String part = ref.substring(ref.indexOf("Received:") + 9, ref.indexOf("|")).trim();
                return part; // e.g. "₱500.00"
            }
        } catch (Exception ignored) {}
        return "";
    }

    private String parseChange(String ref) {
        if (ref == null || ref.isBlank()) return "";
        // Matches "Change: ₱NNN.NN"
        try {
            if (ref.contains("Change:")) {
                String part = ref.substring(ref.indexOf("Change:") + 7).trim();
                return part; // e.g. "₱50.00"
            }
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
}