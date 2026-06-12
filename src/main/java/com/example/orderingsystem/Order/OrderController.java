package com.example.orderingsystem.Order;

import com.example.orderingsystem.AddFood.FoodDAO;
import com.example.orderingsystem.AddFood.MenuItem;
import com.example.orderingsystem.Inventory.InventoryDAO;
import com.example.orderingsystem.MenuManagement.Category;
import com.example.orderingsystem.MenuManagement.CategoryDAO;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public class OrderController {

    // Left panel
    @FXML private VBox categoryContainer;

    // Middle panel
    @FXML private Label selectedCategoryLabel;
    @FXML private FlowPane foodItemsPane;
    @FXML private Label noFoodLabel;

    // Right panel - Cart
    @FXML private TableView<CartItem> cartTable;
    @FXML private TableColumn<CartItem, String>  cartNameCol;
    @FXML private TableColumn<CartItem, Integer> cartQtyCol;
    @FXML private TableColumn<CartItem, Double>  cartPriceCol;
    @FXML private TableColumn<CartItem, Double>  cartSubtotalCol;
    @FXML private Label   totalLabel;
    @FXML private Button  clearCartBtn;
    @FXML private Button  placeOrderBtn;

    // Customer info
    @FXML private TextField customerNameField;

    // Notes only
    @FXML private TextArea orderNotesField;

    private final ObservableList<CartItem> cartItems = FXCollections.observableArrayList();
    private Category currentCategory;

    @FXML
    public void initialize() {
        setupCartTable();
        loadCategories();
        noFoodLabel.setVisible(true);
        foodItemsPane.setVisible(false);
    }

    private void loadCategories() {
        categoryContainer.getChildren().clear();
        List<Category> categories = CategoryDAO.getAllCategories();
        if (categories.isEmpty()) {
            Label empty = new Label("No categories found.");
            empty.setStyle("-fx-text-fill: #888; -fx-font-size: 13px;");
            categoryContainer.getChildren().add(empty);
            return;
        }
        for (Category c : categories) {
            categoryContainer.getChildren().add(createCategoryButton(c));
        }
    }

    private Button createCategoryButton(Category c) {
        Button btn = new Button(c.getName());
        btn.setPrefWidth(180);
        btn.setPrefHeight(45);
        String idle = "-fx-background-color:#ffffff;-fx-border-color:#e0e0e0;" +
                "-fx-border-radius:8;-fx-background-radius:8;" +
                "-fx-font-size:14px;-fx-cursor:hand;-fx-text-fill:#333333;";
        String hover = "-fx-background-color:#f0f4ff;-fx-border-color:#4a6cf7;" +
                "-fx-border-radius:8;-fx-background-radius:8;" +
                "-fx-font-size:14px;-fx-cursor:hand;-fx-text-fill:#4a6cf7;";
        String active = "-fx-background-color:#4a6cf7;-fx-border-color:#4a6cf7;" +
                "-fx-border-radius:8;-fx-background-radius:8;" +
                "-fx-font-size:14px;-fx-cursor:hand;" +
                "-fx-text-fill:white;-fx-font-weight:bold;";
        btn.setStyle(idle);
        btn.setOnMouseEntered(e -> { if (currentCategory == null || currentCategory.getId() != c.getId()) btn.setStyle(hover); });
        btn.setOnMouseExited(e  -> { if (currentCategory == null || currentCategory.getId() != c.getId()) btn.setStyle(idle); });
        btn.setOnAction(e -> {
            currentCategory = c;
            resetAllCategoryButtons();
            btn.setStyle(active);
            loadFoodsForCategory(c);
        });
        return btn;
    }

    private void resetAllCategoryButtons() {
        String idle = "-fx-background-color:#ffffff;-fx-border-color:#e0e0e0;" +
                "-fx-border-radius:8;-fx-background-radius:8;" +
                "-fx-font-size:14px;-fx-cursor:hand;-fx-text-fill:#333333;";
        categoryContainer.getChildren().forEach(node -> {
            if (node instanceof Button b) b.setStyle(idle);
        });
    }

    private void loadFoodsForCategory(Category category) {
        selectedCategoryLabel.setText(category.getName());
        foodItemsPane.getChildren().clear();
        List<MenuItem> foods = FoodDAO.getFoodsByCategory(category.getId());
        if (foods.isEmpty()) {
            noFoodLabel.setText("No food items in this category.");
            noFoodLabel.setVisible(true);
            foodItemsPane.setVisible(false);
            return;
        }
        noFoodLabel.setVisible(false);
        foodItemsPane.setVisible(true);
        for (MenuItem item : foods) foodItemsPane.getChildren().add(createFoodCard(item));
    }

    private VBox createFoodCard(MenuItem item) {
        VBox card = new VBox(8);
        card.setPrefWidth(150);
        card.setPrefHeight(130);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(12));
        String idle = "-fx-background-color:#ffffff;-fx-border-color:#e8e8e8;" +
                "-fx-border-radius:12;-fx-background-radius:12;" +
                "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.08),6,0,0,2);-fx-cursor:hand;";
        String hover = "-fx-background-color:#f5f7ff;-fx-border-color:#4a6cf7;" +
                "-fx-border-radius:12;-fx-background-radius:12;" +
                "-fx-effect:dropshadow(gaussian,rgba(74,108,247,0.2),10,0,0,3);-fx-cursor:hand;";
        card.setStyle(idle);

        Label nameLabel = new Label(item.getName());
        nameLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
        nameLabel.setTextFill(Color.web("#222222"));
        nameLabel.setWrapText(true);
        nameLabel.setAlignment(Pos.CENTER);

        Label priceLabel = new Label(String.format("₱%.2f", item.getSellingPrice()));
        priceLabel.setFont(Font.font("System", 13));
        priceLabel.setTextFill(Color.web("#4a6cf7"));

        Button addBtn = new Button("+ Add to Cart");
        addBtn.setStyle("-fx-background-color:#4a6cf7;-fx-text-fill:white;" +
                "-fx-font-size:12px;-fx-background-radius:6;-fx-cursor:hand;-fx-padding:5 10;");
        addBtn.setOnAction(e -> addToCart(item));

        card.setOnMouseEntered(e -> card.setStyle(hover));
        card.setOnMouseExited(e  -> card.setStyle(idle));
        card.getChildren().addAll(nameLabel, priceLabel, addBtn);
        return card;
    }

    private void addToCart(MenuItem item) {
        Optional<CartItem> existing = cartItems.stream()
                .filter(ci -> ci.getId() == item.getId()).findFirst();
        if (existing.isPresent()) {
            existing.get().setQuantity(existing.get().getQuantity() + 1);
            cartTable.refresh();
        } else {
            cartItems.add(new CartItem(item));
        }
        updateTotal();
    }

    private void setupCartTable() {
        cartTable.setItems(cartItems);
        cartTable.setPlaceholder(new Label("Cart is empty"));

        cartNameCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));

        cartQtyCol.setCellValueFactory(data ->
                new SimpleIntegerProperty(data.getValue().getQuantity()).asObject());
        cartQtyCol.setCellFactory(col -> new TableCell<>() {
            private final Button minus    = new Button("-");
            private final Label  qtyLabel = new Label();
            private final Button plus     = new Button("+");
            private final HBox   box      = new HBox(6, minus, qtyLabel, plus);
            {
                box.setAlignment(Pos.CENTER);
                String s = "-fx-background-color:#f0f0f0;-fx-font-weight:bold;" +
                        "-fx-background-radius:4;-fx-min-width:26;-fx-min-height:26;-fx-cursor:hand;";
                minus.setStyle(s); plus.setStyle(s);
                qtyLabel.setMinWidth(24);
                qtyLabel.setAlignment(Pos.CENTER);
                minus.setOnAction(e -> {
                    CartItem item = getTableView().getItems().get(getIndex());
                    if (item.getQuantity() > 1) item.setQuantity(item.getQuantity() - 1);
                    else cartItems.remove(item);
                    getTableView().refresh(); updateTotal();
                });
                plus.setOnAction(e -> {
                    CartItem item = getTableView().getItems().get(getIndex());
                    item.setQuantity(item.getQuantity() + 1);
                    getTableView().refresh(); updateTotal();
                });
            }
            @Override protected void updateItem(Integer qty, boolean empty) {
                super.updateItem(qty, empty);
                if (empty || qty == null) { setGraphic(null); return; }
                qtyLabel.setText(String.valueOf(qty));
                setGraphic(box);
            }
        });

        cartPriceCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getPrice()).asObject());
        cartPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                setText(empty || price == null ? null : String.format("₱%.2f", price));
            }
        });

        cartSubtotalCol.setCellValueFactory(data ->
                new SimpleDoubleProperty(data.getValue().getSubtotal()).asObject());
        cartSubtotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double subtotal, boolean empty) {
                super.updateItem(subtotal, empty);
                setText(empty || subtotal == null ? null : String.format("₱%.2f", subtotal));
            }
        });
    }

    private void updateTotal() {
        double total = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        totalLabel.setText(String.format("Total:  ₱%.2f", total));
    }

    @FXML private void handleClearCart() { cartItems.clear(); updateTotal(); }

    @FXML
    private void handlePlaceOrder() {
        if (cartItems.isEmpty()) { new Alert(Alert.AlertType.WARNING, "Your cart is empty!").show(); return; }

        String customerName = customerNameField.getText().trim();
        if (customerName.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Please enter the customer name before placing an order.").show();
            return;
        }

        String notes = orderNotesField.getText().trim();
        double total = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();

        // Low-stock check
        List<String> menuItemNames = cartItems.stream()
                .map(CartItem::getName)
                .collect(java.util.stream.Collectors.toList());
        try {
            InventoryDAO inventoryDAO = new InventoryDAO();
            List<String> lowStockIngredients = inventoryDAO.getLowStockIngredientsForMenuItems(menuItemNames);
            if (!lowStockIngredients.isEmpty()) {
                StringBuilder warning = new StringBuilder("⚠️  The following ingredient(s) are running LOW on stock:\n\n");
                lowStockIngredients.forEach(name -> warning.append("  • ").append(name).append("\n"));
                warning.append("\nYou can still place the order, but please restock soon.");
                Alert a = new Alert(Alert.AlertType.WARNING);
                a.setTitle("Low Stock Warning");
                a.setHeaderText("Some ingredients are low on stock!");
                a.setContentText(warning.toString());
                a.showAndWait();
            }
        } catch (Exception e) { e.printStackTrace(); }

        StringBuilder summary = new StringBuilder("Order Summary:\n\n");
        summary.append("Customer: ").append(customerName).append("\n");
        if (!notes.isEmpty()) summary.append("Notes:    ").append(notes).append("\n");
        summary.append("\n");
        cartItems.forEach(ci -> summary.append(
                String.format("%-20s x%d  ₱%.2f%n", ci.getName(), ci.getQuantity(), ci.getSubtotal())));
        summary.append(String.format("%n%-20s       ₱%.2f", "TOTAL:", total));

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Order");
        confirm.setHeaderText("Place this order?");
        confirm.setContentText(summary.toString());

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                int orderId = OrderDAO.saveOrder(cartItems, total, customerName, notes);
                if (orderId > 0) {
                    cartItems.clear(); updateTotal();
                    customerNameField.clear(); orderNotesField.clear();
                    Alert success = new Alert(Alert.AlertType.INFORMATION);
                    success.setTitle("Success");
                    success.setHeaderText("Order Placed!");
                    success.setContentText("Order #" + orderId + " for " + customerName +
                            " has been placed.\n\nTotal: ₱" + String.format("%.2f", total) +
                            "\n\nInventory will be deducted when the order is marked Complete.");
                    success.showAndWait();
                } else {
                    new Alert(Alert.AlertType.ERROR, "Failed to save order. Please try again.").show();
                }
            }
        });
    }

    @FXML
    private void handlePrintReceipt() {
        if (cartItems.isEmpty()) { new Alert(Alert.AlertType.WARNING, "Cart is empty! Nothing to print.").show(); return; }
        String customerName = customerNameField.getText().trim();
        if (customerName.isEmpty()) { new Alert(Alert.AlertType.WARNING, "Please enter the customer name before printing.").show(); return; }

        double total  = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        String notes  = orderNotesField.getText().trim();
        String receiptText = buildReceiptText(customerName, total, notes);

        javafx.scene.text.Text printText = new javafx.scene.text.Text(receiptText);
        printText.setFont(Font.font("Monospace", 12));
        VBox printNode = new VBox(printText);
        printNode.setPadding(new Insets(20));

        javafx.print.Printer printer = javafx.print.Printer.getDefaultPrinter();
        if (printer == null) { new Alert(Alert.AlertType.ERROR, "No printer found on this system.").show(); return; }
        javafx.print.PrinterJob job = javafx.print.PrinterJob.createPrinterJob();
        if (job == null) { new Alert(Alert.AlertType.ERROR, "Could not create a print job.").show(); return; }

        Stage stage = (Stage) customerNameField.getScene().getWindow();
        if (job.showPrintDialog(stage)) {
            javafx.print.PageLayout pageLayout = job.getJobSettings().getPageLayout();
            printNode.setMaxWidth(pageLayout.getPrintableWidth());
            printNode.setPrefWidth(pageLayout.getPrintableWidth());
            printNode.applyCss(); printNode.layout();
            if (job.printPage(printNode)) {
                job.endJob();
                Alert s = new Alert(Alert.AlertType.INFORMATION);
                s.setTitle("Printed"); s.setHeaderText(null);
                s.setContentText("Receipt sent to printer successfully!");
                s.showAndWait();
            } else { new Alert(Alert.AlertType.ERROR, "Printing failed. Please try again.").show(); }
        }
    }

    private String buildReceiptText(String customerName, double total, String notes) {
        StringBuilder sb = new StringBuilder();
        String line  = "================================\n";
        String dline = "--------------------------------\n";
        sb.append(line).append("                ZNK             \n").append("              Receipt            \n").append(line);
        sb.append(String.format("Customer : %s%n", customerName));
        sb.append(String.format("Date     : %s%n",
                java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM dd, yyyy  HH:mm"))));
        if (!notes.isEmpty()) sb.append(String.format("Notes    : %s%n", notes));
        sb.append(dline).append(String.format("%-18s %4s  %8s%n", "Item", "Qty", "Subtotal")).append(dline);
        for (CartItem item : cartItems)
            sb.append(String.format("%-18s x%-3d  ₱%7.2f%n", item.getName(), item.getQuantity(), item.getSubtotal()));
        sb.append(dline).append(String.format("%-18s       ₱%7.2f%n", "TOTAL:", total));
        sb.append(line).append("      Thank you for dining!     \n").append("       Please come again :)     \n").append(line);
        return sb.toString();
    }
}