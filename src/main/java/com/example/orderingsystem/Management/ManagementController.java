package com.example.orderingsystem.Management;

import com.example.orderingsystem.AddFood.FoodPageController;
import com.example.orderingsystem.Auth.UserManagementController;
import com.example.orderingsystem.Cache.AppCache;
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
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import com.example.orderingsystem.Reservation.PackageDAO;
import javafx.stage.Modality;
import javafx.scene.layout.Priority;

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
    @FXML private TableColumn<Order, String>  orderNotesCol;
    @FXML private TableColumn<Order, String>  orderStatusCol;
    @FXML private TableColumn<Order, String>  orderPaymentCol;
    @FXML private TableColumn<Order, String>  orderGcashCol;
    @FXML private TableColumn<Order, Double>  orderReceivedCol;
    @FXML private TableColumn<Order, Double>  orderChangeCol;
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

    // ── Reservation Packages ──────────────────────────────────────────────────
    @FXML private VBox packageListBox;

    @FXML private TextField        rhSearchName;
    @FXML private DatePicker       rhDatePicker;
    @FXML private ComboBox<String> rhTypeFilter;

    @FXML private UserManagementController userManagementController;

    private final ObservableList<ResHistoryRow> resHistRows = FXCollections.observableArrayList();

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML
    public void initialize() {
        setupMenuManagement();
        setupOrdersTable();
        setupDetailsTable();
        loadAllOrders();
        setupResHistoryTable();
        loadResHistory(null, null, null);
        setupPackageManagement();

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
                AppCache.getInstance().refreshCategories();
                setStatus("Category \"" + name + "\" added.");
            }
        });
    }

    @FXML
    private void handleRenameCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("No Selection", "Please select a category to rename.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog(selected.getName());
        dialog.setTitle("Rename Category");
        dialog.setHeaderText("Rename \"" + selected.getName() + "\"");
        dialog.setContentText("New name:");
        dialog.showAndWait().ifPresent(newName -> {
            newName = newName.trim();
            if (!newName.isEmpty() && !newName.equals(selected.getName())) {
                CategoryDAO.renameCategory(selected.getId(), newName);
                loadCategories();
                AppCache.getInstance().refreshCategories();
                setStatus("Category renamed to \"" + newName + "\".");
            }
        });
    }

    @FXML
    private void handleDeleteCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("No Selection", "Please select a category to delete.");
            return;
        }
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
            AppCache.getInstance().refreshCategories();
            setStatus("Category \"" + selected.getName() + "\" and its foods deleted.");
        }
    }

    private void openFoodPage(Category category) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/orderingsystem/AddFood/FoodPage.fxml"));
            Parent root = loader.load();
            Stage stage = new Stage();
            Scene scene = new Scene(root);

            // ESC closes the food page
            scene.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) stage.close();
            });

            stage.setScene(scene);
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

        orderNotesCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getNotes())));
        orderNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(v); setStyle("-fx-text-fill: #e2e8f0;");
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

        orderPaymentCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getPaymentMethod())));
        orderPaymentCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(v);
                String color = "GCash".equalsIgnoreCase(v) ? "#0077ff" : "#16a34a";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });

        orderGcashCol.setCellValueFactory(data ->
                new SimpleStringProperty(nullToEmpty(data.getValue().getGcashReference())));
        orderGcashCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(v); setStyle("-fx-text-fill: #0077ff;");
            }
        });

        orderReceivedCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getAmountReceived()).asObject());
        orderReceivedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v == 0) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #e2e8f0;");
            }
        });

        orderChangeCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getChangeAmount()).asObject());
        orderChangeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v == 0) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #f59e0b;");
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
                        "  -  " + nullToEmpty(order.getCustomerName()) +
                        "  -  " + order.getOrderDate().format(FORMATTER) +
                        "  -  ₱" + String.format("%.2f", order.getTotalAmount()));
        details.setAll(OrderDAO.getOrderDetails(order.getId()));
    }

    @FXML
    private void handleRefresh() {
        loadAllOrders();
        details.clear();
        selectedOrderLabel.setText("Select an order above to view its items");
    }

    // ══════════════════════════════════════════════════════════════════════════
    // RESERVATION HISTORY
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
        rhGuestsCol.setCellValueFactory(d ->
                new SimpleIntegerProperty(d.getValue().totalGuests).asObject());
        rhAddressCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().address));
        rhPaymentCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentMethod));
        rhPaymentCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(v);
                String color = "GCash".equalsIgnoreCase(v) ? "#06b6d4" : "#a78bfa";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });
        rhPriceCol.setCellValueFactory(d ->
                new SimpleDoubleProperty(d.getValue().price).asObject());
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
        rhCompletedCol.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().completedDate));
        rhCompletedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(v); setStyle("-fx-text-fill: #22c55e;");
            }
        });
        rhNotesCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().notes));
        rhNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) {
                    setText("—"); setStyle("-fx-text-fill: #6b7280;"); return;
                }
                setText(v); setStyle("-fx-text-fill: #e2e8f0;");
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

    private void loadResHistory(String name, String date, String type) {
        resHistRows.clear();
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM history_of_reservation WHERE 1=1");
        if (name != null && !name.isEmpty()) sql.append(" AND LOWER(name_of_client) LIKE LOWER(?)");
        if (date != null && !date.isEmpty()) sql.append(" AND completed_date = ?");
        if (type != null && !type.isEmpty())
            sql.append(" AND LOWER(type_of_reservation) = LOWER(?)");
        sql.append(" ORDER BY id DESC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (name != null && !name.isEmpty()) stmt.setString(idx++, "%" + name + "%");
            if (date != null && !date.isEmpty()) stmt.setString(idx++, date);
            if (type != null && !type.isEmpty()) stmt.setString(idx++, type);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                ResHistoryRow row = new ResHistoryRow();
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
            System.err.println("[loadResHistory] SQL ERROR: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // RESERVATION PACKAGES
    // ══════════════════════════════════════════════════════════════════════════

    private void setupPackageManagement() {
        loadPackages();
    }

    private void loadPackages() {
        packageListBox.getChildren().clear();
        List<PackageDAO.Package> packages = PackageDAO.getAllPackages();

        if (packages.isEmpty()) {
            Label empty = new Label("No packages found.");
            empty.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 13px;");
            packageListBox.getChildren().add(empty);
            return;
        }

        for (PackageDAO.Package pkg : packages) {
            VBox card = new VBox(6);
            card.setStyle(
                    "-fx-background-color: #1a1a2e;" +
                            "-fx-border-color: #2d2d4e;" +
                            "-fx-border-width: 1;" +
                            "-fx-border-radius: 10;" +
                            "-fx-background-radius: 10;" +
                            "-fx-padding: 14 16;");

            HBox headerRow = new HBox();
            headerRow.setAlignment(Pos.CENTER_LEFT);

            Label nameLabel = new Label(pkg.packageName);
            nameLabel.setStyle(
                    "-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
            HBox.setHgrow(nameLabel, Priority.ALWAYS);

            Label priceLabel = new Label("₱" + String.format("%,.2f", pkg.price));
            priceLabel.setStyle(
                    "-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");
            headerRow.getChildren().addAll(nameLabel, priceLabel);

            Label infoLabel = new Label(
                    "🍽 " + (pkg.dishCount == null ? "—" : pkg.dishCount) +
                            "   👥 Up to " + pkg.maxGuests + " guests");
            infoLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");

            Label descLabel = new Label(pkg.description == null ? "" : pkg.description);
            descLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af;");
            descLabel.setWrapText(true);

            HBox btnRow = new HBox(8);
            btnRow.setAlignment(Pos.CENTER_RIGHT);
            btnRow.setPadding(new javafx.geometry.Insets(6, 0, 0, 0));

            Button editBtn = new Button("Edit");
            editBtn.setStyle(
                    "-fx-background-color: #2d2d4e; -fx-text-fill: #f59e0b;" +
                            "-fx-font-size: 12px; -fx-font-weight: bold;" +
                            "-fx-background-radius: 7; -fx-border-color: #f59e0b;" +
                            "-fx-border-width: 1; -fx-border-radius: 7;" +
                            "-fx-cursor: hand; -fx-padding: 6 14;");
            editBtn.setOnAction(e -> handleEditPackage(pkg));

            Button deleteBtn = new Button("Delete");
            deleteBtn.setStyle(
                    "-fx-background-color: #2d2d4e; -fx-text-fill: #ef4444;" +
                            "-fx-font-size: 12px; -fx-font-weight: bold;" +
                            "-fx-background-radius: 7; -fx-border-color: #ef4444;" +
                            "-fx-border-width: 1; -fx-border-radius: 7;" +
                            "-fx-cursor: hand; -fx-padding: 6 14;");
            deleteBtn.setOnAction(e -> handleDeletePackage(pkg));

            btnRow.getChildren().addAll(editBtn, deleteBtn);
            card.getChildren().addAll(headerRow, infoLabel, descLabel, btnRow);
            packageListBox.getChildren().add(card);
        }
    }

    @FXML
    private void handleAddPackage() {
        showPackageDialog(null);
    }

    private void handleEditPackage(PackageDAO.Package pkg) {
        showPackageDialog(pkg);
    }

    private void handleDeletePackage(PackageDAO.Package pkg) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Package");
        confirm.setHeaderText("Delete \"" + pkg.packageName + "\"?");
        confirm.setContentText(
                "Are you sure you want to delete this package?\n" +
                        "This action cannot be undone.");
        confirm.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                boolean success = PackageDAO.deletePackage(pkg.id);
                if (success) {
                    loadPackages();
                } else {
                    new Alert(Alert.AlertType.ERROR, "Failed to delete package.").show();
                }
            }
        });
    }

    private void showPackageDialog(PackageDAO.Package existing) {
        boolean isEdit = existing != null;

        Stage dialogStage = new Stage();
        dialogStage.initModality(Modality.APPLICATION_MODAL);
        dialogStage.setTitle(isEdit ? "Edit Package" : "Add Package");
        dialogStage.setResizable(false);

        Label title = new Label(isEdit ? "Edit Package" : "Add New Package");
        title.setStyle(
                "-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        Label nameLabel = new Label("Package Name");
        nameLabel.setStyle(
                "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #9ca3af;");
        TextField nameField = new TextField(isEdit ? existing.packageName : "");
        nameField.setPromptText("e.g. Package 7, Premium Package...");
        nameField.setPrefHeight(40);
        nameField.setStyle(
                "-fx-font-size: 13px; -fx-background-color: #0f0f1a;" +
                        "-fx-text-fill: #ffffff; -fx-prompt-text-fill: #4b5563;" +
                        "-fx-background-radius: 8; -fx-border-color: #2d2d4e;" +
                        "-fx-border-radius: 8; -fx-padding: 8;");

        Label priceLabel = new Label("Price (₱)");
        priceLabel.setStyle(
                "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #9ca3af;");
        TextField priceField = new TextField(
                isEdit ? String.valueOf((int) existing.price) : "");
        priceField.setPromptText("e.g. 30000");
        priceField.setPrefHeight(40);
        priceField.setStyle(
                "-fx-font-size: 13px; -fx-background-color: #0f0f1a;" +
                        "-fx-text-fill: #ffffff; -fx-prompt-text-fill: #4b5563;" +
                        "-fx-background-radius: 8; -fx-border-color: #2d2d4e;" +
                        "-fx-border-radius: 8; -fx-padding: 8;");
        priceField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*\\.?[0-9]*")) priceField.setText(oldVal);
        });

        Label dishLabel = new Label("Dish Count (e.g. 14 dishes)");
        dishLabel.setStyle(
                "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #9ca3af;");
        TextField dishField = new TextField(
                isEdit ? (existing.dishCount == null ? "" : existing.dishCount) : "");
        dishField.setPromptText("e.g. 14 dishes");
        dishField.setPrefHeight(40);
        dishField.setStyle(
                "-fx-font-size: 13px; -fx-background-color: #0f0f1a;" +
                        "-fx-text-fill: #ffffff; -fx-prompt-text-fill: #4b5563;" +
                        "-fx-background-radius: 8; -fx-border-color: #2d2d4e;" +
                        "-fx-border-radius: 8; -fx-padding: 8;");

        Label guestsLabel = new Label("Max Guests");
        guestsLabel.setStyle(
                "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #9ca3af;");
        TextField guestsField = new TextField(
                isEdit ? String.valueOf(existing.maxGuests) : "");
        guestsField.setPromptText("e.g. 300");
        guestsField.setPrefHeight(40);
        guestsField.setStyle(
                "-fx-font-size: 13px; -fx-background-color: #0f0f1a;" +
                        "-fx-text-fill: #ffffff; -fx-prompt-text-fill: #4b5563;" +
                        "-fx-background-radius: 8; -fx-border-color: #2d2d4e;" +
                        "-fx-border-radius: 8; -fx-padding: 8;");
        guestsField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*")) guestsField.setText(oldVal);
        });

        Label descLabel = new Label("Description / Inclusions");
        descLabel.setStyle(
                "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #9ca3af;");
        TextArea descArea = new TextArea(
                isEdit ? (existing.description == null ? "" : existing.description) : "");
        descArea.setPromptText(
                "e.g. Good for up to 300 guests\n• 3 Soups\n• 5 Main Dishes...");
        descArea.setPrefHeight(130);
        descArea.setWrapText(true);
        descArea.setStyle(
                "-fx-font-size: 13px; -fx-control-inner-background: #0f0f1a;" +
                        "-fx-text-fill: #ffffff; -fx-prompt-text-fill: #4b5563;" +
                        "-fx-background-radius: 8; -fx-border-color: #2d2d4e;" +
                        "-fx-border-radius: 8; -fx-padding: 8;");

        Label errorLabel = new Label("");
        errorLabel.setStyle(
                "-fx-font-size: 12px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");

        Button confirmBtn = new Button(isEdit ? "Save Changes" : "Add Package");
        confirmBtn.setPrefHeight(42);
        confirmBtn.setStyle(
                "-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                        "-fx-font-size: 13px; -fx-font-weight: bold;" +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 20;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefHeight(42);
        cancelBtn.setStyle(
                "-fx-background-color: #2d2d4e; -fx-text-fill: #9ca3af;" +
                        "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #3d3d5e; -fx-border-width: 1;" +
                        "-fx-border-radius: 8; -fx-cursor: hand; -fx-padding: 8 20;");
        cancelBtn.setOnAction(e -> dialogStage.close());

        confirmBtn.setOnAction(e -> {
            String pkgName  = nameField.getText().trim();
            String priceStr = priceField.getText().trim();
            String dish     = dishField.getText().trim();
            String guestStr = guestsField.getText().trim();
            String desc     = descArea.getText().trim();

            if (pkgName.isEmpty())  { errorLabel.setText("Package name is required."); return; }
            if (priceStr.isEmpty()) { errorLabel.setText("Price is required.");         return; }
            if (guestStr.isEmpty()) { errorLabel.setText("Max guests is required.");    return; }

            double price;
            int maxGuests;
            try {
                price = Double.parseDouble(priceStr);
            } catch (NumberFormatException ex) {
                errorLabel.setText("Please enter a valid price.");
                return;
            }
            try {
                maxGuests = Integer.parseInt(guestStr);
            } catch (NumberFormatException ex) {
                errorLabel.setText("Please enter a valid guest count.");
                return;
            }

            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle(isEdit ? "Save Changes" : "Add Package");
            confirm.setHeaderText(null);
            confirm.setContentText(isEdit
                    ? "Save changes to \"" + pkgName + "\"?"
                    : "Add \"" + pkgName + "\" as a new package?");

            confirm.showAndWait().ifPresent(result -> {
                if (result == ButtonType.OK) {
                    boolean success = isEdit
                            ? PackageDAO.updatePackage(
                            existing.id, pkgName, price, dish, desc, maxGuests)
                            : PackageDAO.addPackage(pkgName, price, dish, desc, maxGuests);

                    if (success) {
                        dialogStage.close();
                        loadPackages();
                    } else {
                        errorLabel.setText("Database error. Please try again.");
                    }
                }
            });
        });

        // ESC closes the package dialog
        HBox btnRow = new HBox(10, confirmBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        VBox layout = new VBox(10,
                title,
                nameLabel, nameField,
                priceLabel, priceField,
                dishLabel, dishField,
                guestsLabel, guestsField,
                descLabel, descArea,
                errorLabel,
                btnRow);
        layout.setStyle("-fx-padding: 24; -fx-background-color: #1a1a2e;");

        Scene dialogScene = new Scene(layout, 480, 580);
        dialogScene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) dialogStage.close();
        });

        dialogStage.setScene(dialogScene);
        dialogStage.showAndWait();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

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

    public static class ResHistoryRow {
        public String name, type, date, packageDisplay, address,
                status, paymentMethod, notes, completedDate;
        public int    totalGuests;
        public double price;
    }
}