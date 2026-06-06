package com.example.orderingsystem.Order;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class OrderHistoryController {

    // ── Orders table (FXML-bound columns) ────────────────────────────────────
    @FXML private TableView<Order>           ordersTable;
    @FXML private TableColumn<Order, Integer> orderIdCol;
    @FXML private TableColumn<Order, String>  orderCustomerCol;
    @FXML private TableColumn<Order, String>  orderDateCol;
    @FXML private TableColumn<Order, Double>  orderTotalCol;
    @FXML private TableColumn<Order, String>  orderStatusCol;
    @FXML private TableColumn<Order, Void>    orderActionsCol;

    // ── Extra columns added programmatically (no FXML changes needed) ─────────
    private final TableColumn<Order, String> orderPaymentCol   = new TableColumn<>("Payment");
    private final TableColumn<Order, String> orderReferenceCol = new TableColumn<>("Reference / Change");
    private final TableColumn<Order, String> orderNotesCol     = new TableColumn<>("Notes");

    // ── Details table ─────────────────────────────────────────────────────────
    @FXML private TableView<OrderDetail>          detailsTable;
    @FXML private TableColumn<OrderDetail, String>  detailNameCol;
    @FXML private TableColumn<OrderDetail, Integer> detailQtyCol;
    @FXML private TableColumn<OrderDetail, Double>  detailPriceCol;
    @FXML private TableColumn<OrderDetail, Double>  detailSubtotalCol;

    @FXML private Label selectedOrderLabel;

    private final ObservableList<Order>       orders  = FXCollections.observableArrayList();
    private final ObservableList<OrderDetail> details = FXCollections.observableArrayList();

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ─────────────────────────────────────────────────────────────────────────
    @FXML
    public void initialize() {
        setupOrdersTable();
        setupDetailsTable();
        loadAllOrders();

        ordersTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> {
                    if (newVal != null) loadOrderDetails(newVal);
                }
        );
    }

    // ─────────────────────────────────────────────
    // ORDERS TABLE
    // ─────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    private void setupOrdersTable() {
        ordersTable.setItems(orders);
        ordersTable.setPlaceholder(new Label("No orders found."));

        // ── ID ──
        orderIdCol.setCellValueFactory(data ->
                new SimpleIntegerProperty(data.getValue().getId()).asObject());

        // ── Customer ──
        orderCustomerCol.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getCustomerName() == null ? ""
                                : data.getValue().getCustomerName()));

        // ── Date ──
        orderDateCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getOrderDate().format(FORMATTER)));

        // ── Total ──
        orderTotalCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getTotalAmount()).asObject());
        orderTotalCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double total, boolean empty) {
                super.updateItem(total, empty);
                setText(empty || total == null ? null : String.format("₱%.2f", total));
            }
        });

        // ── Status ──
        orderStatusCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getStatus()));
        orderStatusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    switch (status) {
                        case "Completed" -> setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
                        case "Cancelled" -> setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                        default          -> setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
                    }
                }
            }
        });

        // ── Payment Method (programmatic column) ──
        orderPaymentCol.setPrefWidth(90);
        orderPaymentCol.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPaymentMethod() == null ? ""
                                : data.getValue().getPaymentMethod()));

        // ── Reference / Change (programmatic column) ──
        orderReferenceCol.setPrefWidth(220);
        orderReferenceCol.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getPaymentReference() == null ? ""
                                : data.getValue().getPaymentReference()));
        // Wrap text so "Received: ₱X | Change: ₱Y" fits nicely
        orderReferenceCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String ref, boolean empty) {
                super.updateItem(ref, empty);
                if (empty || ref == null || ref.isBlank()) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(ref);
                    setTooltip(new Tooltip(ref));
                }
            }
        });

        // ── Notes (programmatic column) ──
        orderNotesCol.setPrefWidth(160);
        orderNotesCol.setCellValueFactory(data ->
                new SimpleStringProperty(
                        data.getValue().getNotes() == null ? ""
                                : data.getValue().getNotes()));
        orderNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String note, boolean empty) {
                super.updateItem(note, empty);
                if (empty || note == null || note.isBlank()) {
                    setText(null);
                    setTooltip(null);
                } else {
                    // Truncate long notes in the cell; show full text in tooltip
                    String display = note.length() > 30 ? note.substring(0, 28) + "..." : note;
                    setText(display);
                    setTooltip(new Tooltip(note));
                }
            }
        });

        // ── Actions ──
        orderActionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button completeBtn = new Button("Complete");
            private final Button cancelBtn   = new Button("Cancel");
            private final Button deleteBtn   = new Button("Delete");
            private final HBox   box         = new HBox(6, completeBtn, cancelBtn, deleteBtn);

            {
                box.setAlignment(Pos.CENTER);
                completeBtn.setStyle("""
                        -fx-background-color: #22c55e;
                        -fx-text-fill: white; -fx-font-size: 11px;
                        -fx-background-radius: 4; -fx-cursor: hand;
                        """);
                cancelBtn.setStyle("""
                        -fx-background-color: #f59e0b;
                        -fx-text-fill: white; -fx-font-size: 11px;
                        -fx-background-radius: 4; -fx-cursor: hand;
                        """);
                deleteBtn.setStyle("""
                        -fx-background-color: #ef4444;
                        -fx-text-fill: white; -fx-font-size: 11px;
                        -fx-background-radius: 4; -fx-cursor: hand;
                        """);

                completeBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    if ("Completed".equals(order.getStatus())) return;

                    System.out.println("[COMPLETE] Button pressed for order ID: " + order.getId());
                    OrderDAO.updateOrderStatus(order.getId(), "Completed");
                    System.out.println("[COMPLETE] Status updated to Completed");

                    System.out.println("[COMPLETE] Calling deductInventoryByOrderId...");
                    OrderDAO.deductInventoryByOrderId(order.getId());
                    System.out.println("[COMPLETE] deductInventoryByOrderId finished");

                    List<String> lowStock = OrderDAO.getLowStockWarningsByOrderId(order.getId());
                    order.setStatus("Completed");
                    getTableView().refresh();

                    if (!lowStock.isEmpty()) {
                        StringBuilder warn = new StringBuilder(
                                "The following ingredients are running low:\n\n");
                        for (String name : lowStock) {
                            warn.append("  [!]  ").append(name).append("\n");
                        }
                        warn.append("\nPlease restock before the next order.");

                        Alert lowAlert = new Alert(Alert.AlertType.WARNING);
                        lowAlert.setTitle("Low Stock Warning");
                        lowAlert.setHeaderText("Stock alert for " + lowStock.size() + " ingredient(s)");
                        lowAlert.setContentText(warn.toString());
                        lowAlert.getDialogPane().setMinWidth(420);
                        lowAlert.show();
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
                            selectedOrderLabel.setText("Select an order to view details");
                        }
                    });
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        // ── Add the 3 new programmatic columns AFTER the status col, BEFORE actions ──
        // Insert them between status and actions columns
        int actionsIndex = ordersTable.getColumns().indexOf(orderActionsCol);
        if (actionsIndex >= 0) {
            ordersTable.getColumns().add(actionsIndex, orderNotesCol);
            ordersTable.getColumns().add(actionsIndex, orderReferenceCol);
            ordersTable.getColumns().add(actionsIndex, orderPaymentCol);
        } else {
            // Fallback: just append them
            ordersTable.getColumns().addAll(orderPaymentCol, orderReferenceCol, orderNotesCol);
        }
    }

    // ─────────────────────────────────────────────
    // DETAILS TABLE
    // ─────────────────────────────────────────────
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
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                setText(empty || price == null ? null : String.format("₱%.2f", price));
            }
        });

        detailSubtotalCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getSubtotal()).asObject());
        detailSubtotalCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double subtotal, boolean empty) {
                super.updateItem(subtotal, empty);
                setText(empty || subtotal == null ? null : String.format("₱%.2f", subtotal));
            }
        });
    }

    // ─────────────────────────────────────────────
    // DATA LOADING
    // ─────────────────────────────────────────────
    private void loadAllOrders() {
        orders.setAll(OrderDAO.getAllOrders());
    }

    private void loadOrderDetails(Order order) {
        // Build a rich summary label showing payment & notes too
        StringBuilder label = new StringBuilder();
        label.append("Items for Order #").append(order.getId());
        label.append("  |  Customer: ")
                .append(order.getCustomerName() == null ? "N/A" : order.getCustomerName());
        label.append("  |  ").append(order.getOrderDate().format(FORMATTER));
        label.append("  |  Total: ₱").append(String.format("%.2f", order.getTotalAmount()));

        if (order.getPaymentMethod() != null && !order.getPaymentMethod().isBlank())
            label.append("  |  Payment: ").append(order.getPaymentMethod());

        if (order.getPaymentReference() != null && !order.getPaymentReference().isBlank())
            label.append("  |  ").append(order.getPaymentReference());

        if (order.getNotes() != null && !order.getNotes().isBlank())
            label.append("  |  Notes: ").append(order.getNotes());

        selectedOrderLabel.setText(label.toString());

        List<OrderDetail> orderDetails = OrderDAO.getOrderDetails(order.getId());
        details.setAll(orderDetails);
    }

    @FXML
    private void handleRefresh() {
        loadAllOrders();
        details.clear();
        selectedOrderLabel.setText("Select an order to view details");
    }
}
