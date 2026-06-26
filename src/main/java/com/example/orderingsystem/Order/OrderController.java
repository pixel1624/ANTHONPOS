package com.example.orderingsystem.Order;

import com.example.orderingsystem.AddFood.FoodDAO;
import com.example.orderingsystem.AddFood.MenuItem;
import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Inventory.InventoryDAO;
import com.example.orderingsystem.MenuManagement.Category;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class OrderController {

    @FXML private VBox categoryContainer;
    @FXML private Label selectedCategoryLabel;
    @FXML private FlowPane foodItemsPane;
    @FXML private Label noFoodLabel;

    @FXML private TableView<CartItem> cartTable;
    @FXML private TableColumn<CartItem, String>  cartNameCol;
    @FXML private TableColumn<CartItem, Integer> cartQtyCol;
    @FXML private TableColumn<CartItem, Double>  cartPriceCol;
    @FXML private TableColumn<CartItem, Double>  cartSubtotalCol;
    @FXML private Label   totalLabel;
    @FXML private Button  clearCartBtn;
    @FXML private Button  placeOrderBtn;

    @FXML private TextField customerNameField;
    @FXML private TextArea  orderNotesField;

    @FXML private ToggleGroup paymentToggleGroup;
    @FXML private RadioButton cashRadio;
    @FXML private RadioButton gcashRadio;
    @FXML private VBox        cashPaymentBox;
    @FXML private VBox        gcashPaymentBox;
    @FXML private TextField   amountReceivedField;
    @FXML private Label       changeLabel;
    @FXML private TextField   gcashReferenceField;

    private final ObservableList<CartItem> cartItems = FXCollections.observableArrayList();
    private Category currentCategory;

    // Packaging column — created programmatically so it works without changing the FXML column list
    private TableColumn<CartItem, Void> cartPackagingCol;

    @FXML
    public void initialize() {
        setupCartTable();
        loadCategories();
        noFoodLabel.setVisible(true);
        foodItemsPane.setVisible(false);
        setupPaymentToggle();
        listenToCategoryChanges();
    }

    private void listenToCategoryChanges() {
        AppCache.getInstance().getCategories().addListener(
                (ListChangeListener<Category>) change ->
                        Platform.runLater(this::loadCategories)
        );
    }

    // ── Payment ───────────────────────────────────────────────────────────────

    private void setupPaymentToggle() {
        cashPaymentBox.setVisible(true);
        cashPaymentBox.setManaged(true);
        gcashPaymentBox.setVisible(false);
        gcashPaymentBox.setManaged(false);

        paymentToggleGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == cashRadio) {
                cashPaymentBox.setVisible(true);
                cashPaymentBox.setManaged(true);
                gcashPaymentBox.setVisible(false);
                gcashPaymentBox.setManaged(false);
                recalcChange();
            } else {
                cashPaymentBox.setVisible(false);
                cashPaymentBox.setManaged(false);
                gcashPaymentBox.setVisible(true);
                gcashPaymentBox.setManaged(true);
            }
        });

        amountReceivedField.textProperty().addListener((obs, o, n) -> recalcChange());
    }

    private void recalcChange() {
        try {
            double received = Double.parseDouble(amountReceivedField.getText().trim());
            double total    = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
            double change   = received - total;
            if (change < 0) {
                changeLabel.setText("Change:  ₱0.00  ⚠ Insufficient");
                changeLabel.setStyle(
                        "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #ef4444;");
            } else {
                changeLabel.setText(String.format("Change:  ₱%.2f", change));
                changeLabel.setStyle(
                        "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #22c55e;");
            }
        } catch (NumberFormatException e) {
            changeLabel.setText("Change:  ₱0.00");
            changeLabel.setStyle(
                    "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
        }
    }

    // ── Categories ────────────────────────────────────────────────────────────

    private void loadCategories() {
        categoryContainer.getChildren().clear();
        List<Category> cats = AppCache.getInstance().getCategories();
        if (cats.isEmpty()) {
            Label empty = new Label("No categories found.");
            empty.setStyle("-fx-text-fill: #888; -fx-font-size: 13px;");
            categoryContainer.getChildren().add(empty);
            return;
        }
        for (Category c : cats) {
            categoryContainer.getChildren().add(createCategoryButton(c));
        }

        if (currentCategory != null) {
            boolean stillExists = cats.stream()
                    .anyMatch(c -> c.getId() == currentCategory.getId());
            if (!stillExists) {
                currentCategory = null;
                selectedCategoryLabel.setText("");
                foodItemsPane.getChildren().clear();
                noFoodLabel.setVisible(true);
                foodItemsPane.setVisible(false);
            }
        }
    }

    private Button createCategoryButton(Category c) {
        Button btn = new Button(c.getName());
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setPrefHeight(55);

        String idle =
                "-fx-background-color:#000000;" +
                        "-fx-border-color:#000000;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:14;" +
                        "-fx-background-radius:14;" +
                        "-fx-font-size:14px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-cursor:hand;" +
                        "-fx-text-fill:white;";

        String hover =
                "-fx-background-color:#111111;" +
                        "-fx-border-color:#000000;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:14;" +
                        "-fx-background-radius:14;" +
                        "-fx-font-size:14px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-cursor:hand;" +
                        "-fx-text-fill:white;" +
                        "-fx-effect:dropshadow(gaussian,#000000,20,0.6,0,0);";

        String active =
                "-fx-background-color:#000000;" +
                        "-fx-border-color:#000000;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:14;" +
                        "-fx-background-radius:14;" +
                        "-fx-font-size:14px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-cursor:hand;" +
                        "-fx-text-fill:white;" +
                        "-fx-effect:dropshadow(gaussian,#000000,25,0.8,0,0);";

        btn.setStyle(idle);
        btn.setOnMouseEntered(e -> {
            if (currentCategory == null || currentCategory.getId() != c.getId())
                btn.setStyle(hover);
        });
        btn.setOnMouseExited(e -> {
            if (currentCategory == null || currentCategory.getId() != c.getId())
                btn.setStyle(idle);
        });
        btn.setOnAction(e -> {
            currentCategory = c;
            resetAllCategoryButtons();
            btn.setStyle(active);
            loadFoodsForCategory(c);
        });
        return btn;
    }

    private void resetAllCategoryButtons() {
        String idle =
                "-fx-background-color:#000000;-fx-border-color:#000000;" +
                        "-fx-border-radius:8;-fx-background-radius:8;" +
                        "-fx-font-size:14px;-fx-cursor:hand;-fx-text-fill:white;";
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
        card.setPrefWidth(180);
        card.setPrefHeight(180);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(12));

        String idle =
                "-fx-background-color:#000000;" +
                        "-fx-border-color:#111111;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:16;" +
                        "-fx-background-radius:16;" +
                        "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),10,0,0,3);" +
                        "-fx-cursor:hand;";

        String hover =
                "-fx-background-color:#111111;" +
                        "-fx-border-color:#000000;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:16;" +
                        "-fx-background-radius:16;" +
                        "-fx-effect:dropshadow(gaussian,#000000,20,0.7,0,0);" +
                        "-fx-cursor:hand;" +
                        "-fx-translate-y:-4;";

        card.setStyle(idle);

        Label nameLabel = new Label(item.getName());
        nameLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
        nameLabel.setTextFill(Color.WHITE);
        nameLabel.setWrapText(true);
        nameLabel.setAlignment(Pos.CENTER);

        Label priceLabel = new Label(String.format("₱%.2f", item.getSellingPrice()));
        priceLabel.setFont(Font.font("System", 13));
        priceLabel.setTextFill(Color.WHITE);

        Button addBtn = new Button("+ Add to Cart");
        addBtn.setStyle(
                "-fx-background-color:white;" +
                        "-fx-text-fill:black;" +
                        "-fx-font-size:12px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-background-radius:8;" +
                        "-fx-cursor:hand;" +
                        "-fx-padding:6 12;");
        addBtn.setOnAction(e -> addToCart(item));

        card.setOnMouseEntered(e -> card.setStyle(hover));
        card.setOnMouseExited(e  -> card.setStyle(idle));
        card.getChildren().addAll(nameLabel, priceLabel, addBtn);
        return card;
    }

    private void addToCart(MenuItem item) {
        // Only merge into an existing row if it has the same food AND no packaging.
        // Rows with packaging are treated as distinct entries (different serving style),
        // so clicking the card again always creates a fresh unpackaged row for that food.
        Optional<CartItem> existing = cartItems.stream()
                .filter(ci -> ci.getId() == item.getId() && !ci.hasPackaging())
                .findFirst();
        if (existing.isPresent()) {
            existing.get().setQuantity(existing.get().getQuantity() + 1);
            cartTable.refresh();
        } else {
            cartItems.add(new CartItem(item));
        }
        updateTotal();
        recalcChange();
    }

    // ── Cart Table ────────────────────────────────────────────────────────────

    private void setupCartTable() {
        cartTable.setItems(cartItems);
        cartTable.setPlaceholder(new Label("Cart is empty"));

        cartNameCol.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getName()));

        // Qty column with ± buttons
        cartQtyCol.setCellValueFactory(data ->
                new SimpleIntegerProperty(data.getValue().getQuantity()).asObject());
        cartQtyCol.setCellFactory(col -> new TableCell<>() {
            private final Button minus    = new Button("-");
            private final Label  qtyLabel = new Label();
            private final Button plus     = new Button("+");
            private final HBox   box      = new HBox(6, minus, qtyLabel, plus);
            {
                box.setAlignment(Pos.CENTER);
                String s =
                        "-fx-background-color:#f0f0f0;-fx-font-weight:bold;" +
                                "-fx-background-radius:4;-fx-min-width:26;" +
                                "-fx-min-height:26;-fx-cursor:hand;";
                minus.setStyle(s); plus.setStyle(s);
                qtyLabel.setMinWidth(24);
                qtyLabel.setAlignment(Pos.CENTER);
                minus.setOnAction(e -> {
                    CartItem item = getTableView().getItems().get(getIndex());
                    if (item.getQuantity() > 1) item.setQuantity(item.getQuantity() - 1);
                    else cartItems.remove(item);
                    getTableView().refresh(); updateTotal(); recalcChange();
                });
                plus.setOnAction(e -> {
                    CartItem item = getTableView().getItems().get(getIndex());
                    item.setQuantity(item.getQuantity() + 1);
                    getTableView().refresh(); updateTotal(); recalcChange();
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

        // ── Packaging column (📦 button) ──────────────────────────────────────
        cartPackagingCol = new TableColumn<>("📦");
        cartPackagingCol.setPrefWidth(50);
        cartPackagingCol.setMinWidth(45);
        cartPackagingCol.setMaxWidth(60);
        cartPackagingCol.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("📦");
            {
                btn.setStyle(
                        "-fx-background-color: transparent;" +
                        "-fx-font-size: 16px;" +
                        "-fx-cursor: hand;" +
                        "-fx-padding: 2 4;");
                btn.setTooltip(new Tooltip("Select packaging / utensils"));
                btn.setOnAction(e -> {
                    CartItem item = getTableView().getItems().get(getIndex());
                    openPackagingDialog(item);
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty) { setGraphic(null); return; }
                CartItem item = getTableView().getItems().get(getIndex());
                // Tint the button green if packaging has been selected
                if (item.hasPackaging()) {
                    btn.setStyle(
                            "-fx-background-color: #dcfce7;" +
                            "-fx-background-radius: 6;" +
                            "-fx-font-size: 15px;" +
                            "-fx-cursor: hand;" +
                            "-fx-padding: 2 4;");
                } else {
                    btn.setStyle(
                            "-fx-background-color: transparent;" +
                            "-fx-font-size: 16px;" +
                            "-fx-cursor: hand;" +
                            "-fx-padding: 2 4;");
                }
                setGraphic(btn);
            }
        });
        cartTable.getColumns().add(cartPackagingCol);
    }

    // ── Packaging dialog ──────────────────────────────────────────────────────

    private void openPackagingDialog(CartItem cartItem) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(
                    "/com/example/orderingsystem/Ordering/PackagingSelection.fxml"));
            javafx.scene.Parent root = loader.load();

            PackagingSelectionController ctrl = loader.getController();
            ctrl.setCartItem(cartItem);

            Stage dialog = new Stage();
            dialog.setTitle("Packaging / Utensils — " + cartItem.getName());
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setScene(new Scene(root));
            dialog.setResizable(false);
            dialog.showAndWait();

            if (ctrl.isConfirmed()) {
                List<SelectedPackaging> result = ctrl.getResult();
                cartItem.setSelectedPackaging(result);

                // If the cashier cleared all packaging from this row, check whether
                // another unpackaged row for the same food already exists.
                // If so, merge this row into that one and remove the duplicate.
                if (!cartItem.hasPackaging()) {
                    Optional<CartItem> sibling = cartItems.stream()
                            .filter(ci -> ci != cartItem
                                    && ci.getId() == cartItem.getId()
                                    && !ci.hasPackaging())
                            .findFirst();
                    if (sibling.isPresent()) {
                        sibling.get().setQuantity(sibling.get().getQuantity() + cartItem.getQuantity());
                        cartItems.remove(cartItem);
                    }
                }

                cartTable.refresh();
            }
        } catch (IOException ex) {
            ex.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Could not open packaging dialog.").show();
        }
    }

    /** Show a read-only popup summarising the packaging on a cart item. */
    private void showPackagingSummary(CartItem cartItem) {
        if (!cartItem.hasPackaging()) {
            new Alert(Alert.AlertType.INFORMATION,
                    "No packaging selected for " + cartItem.getName() + ".").show();
            return;
        }
        StringBuilder sb = new StringBuilder("Packaging for " + cartItem.getName() + ":\n\n");
        for (SelectedPackaging sp : cartItem.getSelectedPackaging()) {
            sb.append(String.format("  • %s — %.0f %s%n",
                    sp.getName(), sp.getQuantity(), sp.getUnit()));
        }
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Packaging Summary");
        a.setHeaderText(cartItem.getName());
        a.setContentText(sb.toString());
        a.showAndWait();
    }

    private void updateTotal() {
        double total = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        totalLabel.setText(String.format("Total:  ₱%.2f", total));
    }

    @FXML
    private void handleClearCart() {
        cartItems.clear();
        updateTotal();
        amountReceivedField.clear();
        recalcChange();
    }

    // ── Place Order ───────────────────────────────────────────────────────────

    @FXML
    private void handlePlaceOrder() {
        if (cartItems.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Your cart is empty!").show();
            return;
        }

        String customerName = customerNameField.getText().trim();
        if (customerName.isEmpty()) {
            new Alert(Alert.AlertType.WARNING,
                    "Please enter the customer name before placing an order.").show();
            return;
        }

        String notes         = orderNotesField.getText().trim();
        double total         = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        boolean isCash       = cashRadio.isSelected();
        String paymentMethod = isCash ? "Cash" : "GCash";

        double amountReceived = 0;
        double changeAmount   = 0;
        String gcashReference = "";

        if (isCash) {
            String receivedText = amountReceivedField.getText().trim();
            if (receivedText.isEmpty()) {
                new Alert(Alert.AlertType.WARNING,
                        "Please enter the amount received.").show();
                return;
            }
            try {
                amountReceived = Double.parseDouble(receivedText);
            } catch (NumberFormatException e) {
                new Alert(Alert.AlertType.WARNING,
                        "Amount received must be a valid number.").show();
                return;
            }
            if (amountReceived < total) {
                new Alert(Alert.AlertType.WARNING,
                        String.format("Amount received (₱%.2f) is less than the total (₱%.2f).",
                                amountReceived, total)).show();
                return;
            }
            changeAmount = amountReceived - total;
        } else {
            gcashReference = gcashReferenceField.getText().trim();
            if (gcashReference.isEmpty()) {
                new Alert(Alert.AlertType.WARNING,
                        "Please enter the GCash reference number.").show();
                return;
            }
        }

        // Low-stock check (ingredients)
        List<String> menuItemNames = cartItems.stream()
                .map(CartItem::getName)
                .collect(Collectors.toList());
        try {
            InventoryDAO inventoryDAO = new InventoryDAO();
            List<String> lowStock =
                    inventoryDAO.getLowStockIngredientsForMenuItems(menuItemNames);
            if (!lowStock.isEmpty()) {
                StringBuilder warning = new StringBuilder(
                        "⚠️  The following ingredient(s) are running LOW on stock:\n\n");
                lowStock.forEach(n -> warning.append("  • ").append(n).append("\n"));
                warning.append("\nYou can still place the order, but please restock soon.");
                Alert a = new Alert(Alert.AlertType.WARNING);
                a.setTitle("Low Stock Warning");
                a.setHeaderText("Some ingredients are low on stock!");
                a.setContentText(warning.toString());
                a.showAndWait();
            }
        } catch (Exception e) { e.printStackTrace(); }

        // Build order summary
        StringBuilder summary = new StringBuilder("Order Summary:\n\n");
        summary.append("Customer : ").append(customerName).append("\n");
        summary.append("Payment  : ").append(paymentMethod).append("\n");
        if (isCash) {
            summary.append(String.format("Received : ₱%.2f%n", amountReceived));
            summary.append(String.format("Change   : ₱%.2f%n", changeAmount));
        } else {
            summary.append("GCash Ref: ").append(gcashReference).append("\n");
        }
        if (!notes.isEmpty()) summary.append("Notes    : ").append(notes).append("\n");
        summary.append("\n");
        for (CartItem ci : cartItems) {
            summary.append(String.format("%-20s x%d  ₱%.2f%n",
                    ci.getName(), ci.getQuantity(), ci.getSubtotal()));
            if (ci.hasPackaging()) {
                for (SelectedPackaging sp : ci.getSelectedPackaging()) {
                    summary.append(String.format("    + %-16s %.0f %s%n",
                            sp.getName(), sp.getQuantity(), sp.getUnit()));
                }
            }
        }
        summary.append(String.format("%n%-20s       ₱%.2f", "TOTAL:", total));

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Order");
        confirm.setHeaderText("Place this order?");
        confirm.setContentText(summary.toString());

        final double finalAmountReceived = amountReceived;
        final double finalChangeAmount   = changeAmount;
        final String finalGcashRef       = gcashReference;

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                int orderId = OrderDAO.saveOrder(
                        cartItems, total, customerName, notes,
                        paymentMethod, finalGcashRef,
                        finalAmountReceived, finalChangeAmount);

                if (orderId > 0) {
                    cartItems.clear();
                    updateTotal();
                    customerNameField.clear();
                    orderNotesField.clear();
                    amountReceivedField.clear();
                    gcashReferenceField.clear();
                    recalcChange();

                    String successMsg =
                            "Order #" + orderId + " for " + customerName +
                                    " has been placed.\n\nTotal: ₱" +
                                    String.format("%.2f", total) +
                                    "\nPayment: " + paymentMethod;
                    if (isCash)
                        successMsg += String.format(
                                "\nReceived: ₱%.2f  |  Change: ₱%.2f",
                                finalAmountReceived, finalChangeAmount);
                    else
                        successMsg += "\nGCash Ref: " + finalGcashRef;
                    successMsg +=
                            "\n\nInventory will be deducted when the order is marked Complete.";

                    Alert success = new Alert(Alert.AlertType.INFORMATION);
                    success.setTitle("Success");
                    success.setHeaderText("Order Placed!");
                    success.setContentText(successMsg);
                    success.showAndWait();
                } else {
                    new Alert(Alert.AlertType.ERROR,
                            "Failed to save order. Please try again.").show();
                }
            }
        });
    }

    // ── Print Receipt ─────────────────────────────────────────────────────────

    @FXML
    private void handlePrintReceipt() {
        if (cartItems.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Cart is empty! Nothing to print.").show();
            return;
        }
        String customerName = customerNameField.getText().trim();
        if (customerName.isEmpty()) {
            new Alert(Alert.AlertType.WARNING,
                    "Please enter the customer name before printing.").show();
            return;
        }

        double total  = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        String notes  = orderNotesField.getText().trim();
        boolean isCash = cashRadio.isSelected();
        String paymentMethod = isCash ? "Cash" : "GCash";

        double amountReceived = 0;
        double changeAmount   = 0;
        String gcashRef       = "";

        if (isCash) {
            try {
                amountReceived = Double.parseDouble(amountReceivedField.getText().trim());
            } catch (Exception ignored) {}
            changeAmount = Math.max(0, amountReceived - total);
        } else {
            gcashRef = gcashReferenceField.getText().trim();
        }

        String receiptText = buildReceiptText(customerName, total, notes, paymentMethod,
                amountReceived, changeAmount, gcashRef);

        javafx.scene.text.Text printText = new javafx.scene.text.Text(receiptText);
        printText.setFont(Font.font("Monospace", 12));
        VBox printNode = new VBox(printText);
        printNode.setPadding(new Insets(20));

        javafx.print.Printer printer = javafx.print.Printer.getDefaultPrinter();
        if (printer == null) {
            new Alert(Alert.AlertType.ERROR, "No printer found on this system.").show();
            return;
        }
        javafx.print.PrinterJob job = javafx.print.PrinterJob.createPrinterJob();
        if (job == null) {
            new Alert(Alert.AlertType.ERROR, "Could not create a print job.").show();
            return;
        }

        Stage stage = (Stage) customerNameField.getScene().getWindow();
        if (job.showPrintDialog(stage)) {
            javafx.print.PageLayout pageLayout = job.getJobSettings().getPageLayout();
            printNode.setMaxWidth(pageLayout.getPrintableWidth());
            printNode.setPrefWidth(pageLayout.getPrintableWidth());
            printNode.applyCss();
            printNode.layout();
            if (job.printPage(printNode)) {
                job.endJob();
                Alert s = new Alert(Alert.AlertType.INFORMATION);
                s.setTitle("Printed");
                s.setHeaderText(null);
                s.setContentText("Receipt sent to printer successfully!");
                s.showAndWait();
            } else {
                new Alert(Alert.AlertType.ERROR, "Printing failed. Please try again.").show();
            }
        }
    }

    private String buildReceiptText(String customerName, double total, String notes,
                                    String paymentMethod, double amountReceived,
                                    double changeAmount, String gcashRef) {
        StringBuilder sb = new StringBuilder();
        String line  = "================================\n";
        String dline = "--------------------------------\n";
        sb.append(line)
                .append("                ZNK             \n")
                .append("              Receipt            \n")
                .append(line);
        sb.append(String.format("Customer : %s%n", customerName));
        sb.append(String.format("Date     : %s%n",
                java.time.LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("MMM dd, yyyy  HH:mm"))));
        sb.append(String.format("Payment  : %s%n", paymentMethod));
        if (!notes.isEmpty()) sb.append(String.format("Notes    : %s%n", notes));
        sb.append(dline)
                .append(String.format("%-18s %4s  %8s%n", "Item", "Qty", "Subtotal"))
                .append(dline);
        for (CartItem item : cartItems) {
            sb.append(String.format("%-18s x%-3d  ₱%7.2f%n",
                    item.getName(), item.getQuantity(), item.getSubtotal()));
            if (item.hasPackaging()) {
                for (SelectedPackaging sp : item.getSelectedPackaging()) {
                    sb.append(String.format("  + %-16s%.0f %s%n",
                            sp.getName(), sp.getQuantity(), sp.getUnit()));
                }
            }
        }
        sb.append(dline)
                .append(String.format("%-18s       ₱%7.2f%n", "TOTAL:", total));
        sb.append(dline);
        if ("Cash".equals(paymentMethod)) {
            sb.append(String.format("%-18s       ₱%7.2f%n", "Received:", amountReceived));
            sb.append(String.format("%-18s       ₱%7.2f%n", "Change:", changeAmount));
        } else {
            sb.append(String.format("GCash Ref: %s%n", gcashRef));
        }
        sb.append(line)
                .append("      Thank you for dining!     \n")
                .append("       Please come again 🙂     \n")
                .append(line);
        return sb.toString();
    }
}
