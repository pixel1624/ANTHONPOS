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
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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

    @FXML private TextField phoneNumberField;
    @FXML private TextField locationField;
    private String selectedDeliveryTime = "";

    @FXML private ToggleGroup paymentToggleGroup;
    @FXML private RadioButton cashRadio;
    @FXML private RadioButton gcashRadio;
    @FXML private VBox        cashPaymentBox;
    @FXML private VBox        gcashPaymentBox;
    @FXML private TextField   amountReceivedField;
    @FXML private Label       changeLabel;
    @FXML private TextField   gcashReferenceField;

    @FXML private Button timePickerBtn;

    private final ObservableList<CartItem> cartItems = FXCollections.observableArrayList();
    private Category currentCategory;

    private TableColumn<CartItem, Void> cartPackagingCol;

    // Tracks the last saved order ID for receipt / invoice printing
    private int lastOrderId = -1;
    // Tracks the last saved invoice number (e.g. INV-20260715-0042) for receipt / invoice printing
    private String lastInvoiceNumber = null;

    // ── Snapshot of the most recently PLACED order ──────────────────────────
    // Cart, customer fields, and payment fields all get cleared right after an
    // order is saved. Without this snapshot, Print Receipt / Generate Invoice
    // would have nothing real to render afterward and would fall back to
    // "PREVIEW" placeholders forever. This snapshot is what lets those buttons
    // reprint the ACTUAL saved order (with its real Order ID + Invoice #)
    // even after the cart has been emptied.
    private final List<CartItem> lastOrderItems = new ArrayList<>();
    private double lastOrderTotal;
    private String lastOrderCustomerName   = "";
    private String lastOrderNotes          = "";
    private String lastOrderPaymentMethod  = "";
    private String lastOrderGcashRef       = "";
    private String lastOrderPhone          = "";
    private String lastOrderLocation       = "";
    private String lastOrderDeliveryTime   = "";
    private double lastOrderAmountReceived;
    private double lastOrderChangeAmount;
    private LocalDateTime lastOrderDateTime;

    // Business info (shared by Receipt + Sales Invoice)
    private static final String BIZ_NAME     = "Zeny's and Kids Cuisine";
    private static final String BIZ_ADDRESS  = "376 Banana St. NAPICO Manggahan Pasig City";
    private static final String BIZ_PHONE    = "(02) 7955 3994";
    private static final String BIZ_WEBSITE  = "www.facebook.com/zenyscuisine";
    private static final String BIZ_CONTACT_NAME  = "Anthon Ramos";
    private static final String BIZ_CONTACT_PHONE = "(02) 955 3994";
    private static final String BIZ_CONTACT_EMAIL = "Anthonr50@gmail.com";

    @FXML
    public void initialize() {
        setupCartTable();
        loadCategories();
        noFoodLabel.setVisible(true);
        foodItemsPane.setVisible(false);
        setupPaymentToggle();
        listenToCategoryChanges();
        setupPhoneNumberField();
    }

    private void listenToCategoryChanges() {
        AppCache.getInstance().getCategories().addListener(
                (ListChangeListener<Category>) change ->
                        Platform.runLater(this::loadCategories)
        );
    }

    // ── Phone number validation ───────────────────────────────────────────────

    private void setupPhoneNumberField() {
        if (phoneNumberField == null) return;
        phoneNumberField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) return;
            String digits = newVal.replaceAll("[^0-9]", "");
            if (digits.length() > 11) digits = digits.substring(0, 11);
            if (!digits.equals(newVal)) phoneNumberField.setText(digits);
        });
    }

    // ── Time picker ───────────────────────────────────────────────────────────

    @FXML
    private void handleSelectTime() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Select Time");
        dialog.setResizable(false);

        Spinner<Integer> hourSpinner = new Spinner<>(1, 12, 7);
        hourSpinner.setEditable(true);
        hourSpinner.setPrefWidth(70);
        hourSpinner.getEditor().setStyle("-fx-font-size: 16px; -fx-alignment: center;");

        Spinner<Integer> minSpinner = new Spinner<>(0, 59, 0, 1);
        minSpinner.setEditable(true);
        minSpinner.setPrefWidth(70);
        minSpinner.getEditor().setStyle("-fx-font-size: 16px; -fx-alignment: center;");

        ToggleGroup amPmGroup = new ToggleGroup();
        ToggleButton amBtn = new ToggleButton("AM");
        ToggleButton pmBtn = new ToggleButton("PM");
        amBtn.setToggleGroup(amPmGroup);
        pmBtn.setToggleGroup(amPmGroup);
        amBtn.setSelected(true);
        amBtn.setMinWidth(52);
        pmBtn.setMinWidth(52);

        String toggleActive   = "-fx-background-color: #000000; -fx-text-fill: white; " +
                "-fx-font-weight: bold; -fx-font-size: 14px; " +
                "-fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand;";
        String toggleInactive = "-fx-background-color: #FFFFFF; -fx-text-fill: #000000; " +
                "-fx-font-weight: bold; -fx-font-size: 14px; " +
                "-fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand;";

        amBtn.setStyle(toggleActive);
        pmBtn.setStyle(toggleInactive);

        amPmGroup.selectedToggleProperty().addListener((obs, o, n) -> {
            if (n == amBtn) { amBtn.setStyle(toggleActive); pmBtn.setStyle(toggleInactive); }
            else            { pmBtn.setStyle(toggleActive); amBtn.setStyle(toggleInactive); }
        });

        Label colon = new Label(":");
        colon.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        HBox spinnerRow = new HBox(8, hourSpinner, colon, minSpinner, amBtn, pmBtn);
        spinnerRow.setAlignment(Pos.CENTER);

        Button setBtn = new Button("Set Time");
        setBtn.setStyle("-fx-background-color: #000000; -fx-text-fill: white; " +
                "-fx-font-weight: bold; -fx-font-size: 14px; " +
                "-fx-background-radius: 10; -fx-padding: 10 30; -fx-cursor: hand;");
        setBtn.setMaxWidth(Double.MAX_VALUE);

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle("-fx-background-color: #FFFFFF; -fx-text-fill: #000000; " +
                "-fx-font-size: 13px; -fx-background-radius: 10; " +
                "-fx-padding: 10 20; -fx-cursor: hand;");

        setBtn.setOnAction(e -> {
            int hour   = hourSpinner.getValue();
            int minute = minSpinner.getValue();
            String amPm = (amPmGroup.getSelectedToggle() == amBtn) ? "AM" : "PM";
            selectedDeliveryTime = String.format("%d:%02d %s", hour, minute, amPm);
            if (timePickerBtn != null) {
                timePickerBtn.setText("🕐  " + selectedDeliveryTime);
                timePickerBtn.setStyle(
                        "-fx-background-color: #4a6cf7; -fx-text-fill: white; " +
                                "-fx-font-weight: bold; -fx-font-size: 13px; " +
                                "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 14;");
            }
            dialog.close();
        });

        cancelBtn.setOnAction(e -> dialog.close());

        HBox btnRow = new HBox(10, setBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER);
        HBox.setHgrow(setBtn, Priority.ALWAYS);

        Label title = new Label("Select Time");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");

        VBox layout = new VBox(18, title, spinnerRow, btnRow);
        layout.setStyle("-fx-padding: 28; -fx-background-color: #616161; -fx-alignment: center;");
        layout.setPrefWidth(400);

        dialog.setScene(new Scene(layout));
        dialog.showAndWait();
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
                changeLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #ef4444;");
            } else {
                changeLabel.setText(String.format("Change:  ₱%.2f", change));
                changeLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #22c55e;");
            }
        } catch (NumberFormatException e) {
            changeLabel.setText("Change:  ₱0.00");
            changeLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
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
            boolean stillExists = cats.stream().anyMatch(c -> c.getId() == currentCategory.getId());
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
        btn.setPrefWidth(240);
        btn.setMaxWidth(240);
        btn.setPrefHeight(52);

        String idle =
                "-fx-background-color: #242424;" +
                        "-fx-border-color: #0D0D0D;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:14;" +
                        "-fx-background-radius:14;" +
                        "-fx-font-size:14px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-cursor:hand;" +
                        "-fx-text-fill:white;";

        String hover =
                "-fx-background-color: #242424;" +
                        "-fx-border-color: #0D0D0D;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:14;" +
                        "-fx-background-radius:14;" +
                        "-fx-font-size:14px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-cursor:hand;" +
                        "-fx-text-fill:white;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 15, 0.5, 0, 0)";

        String active =
                "-fx-background-color: #242424;" +
                        "-fx-border-color: #0D0D0D;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:14;" +
                        "-fx-background-radius:14;" +
                        "-fx-font-size:14px;" +
                        "-fx-font-weight:bold;" +
                        "-fx-cursor:hand;" +
                        "-fx-text-fill:white;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 15, 0.5, 0, 0)";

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
                "-fx-background-color: #242424;" +
                        "-fx-border-color: #242424;" +
                        "-fx-border-radius: 14;" +
                        "-fx-background-radius: 14;" +
                        "-fx-font-weight:bold;" +
                        "-fx-font-size:14px;-fx-cursor:hand;" +
                        "-fx-text-fill:white;";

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
        card.setPrefWidth(190);
        card.setPrefHeight(180);
        card.setMaxWidth(190);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(12));

        String idle =
                "-fx-background-color: #242424;" +
                        "-fx-border-color: #0D0D0D;" +
                        "-fx-text-fill:white;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:16;" +
                        "-fx-background-radius:16;" +
                        "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),10,0,0,3);" +
                        "-fx-cursor:hand;";

        String hover =
                "-fx-background-color: #242424;" +
                        "-fx-border-color: #0D0D0D;" +
                        "-fx-text-fill:white;" +
                        "-fx-border-width:2;" +
                        "-fx-border-radius:16;" +
                        "-fx-background-radius:16;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 15, 0.5, 0, 0);" +
                        "-fx-cursor:hand;" +
                        "-fx-translate-y:-4;";

        card.setStyle(idle);

        Label nameLabel = new Label(item.getName());
        nameLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
        nameLabel.setTextFill(Color.WHITE);
        nameLabel.setStyle("-fx-text-fill: white;");
        nameLabel.setWrapText(true);
        nameLabel.setAlignment(Pos.CENTER);

        Label priceLabel = new Label(String.format("₱%.2f", item.getSellingPrice()));
        priceLabel.setFont(Font.font("System", 13));
        priceLabel.setTextFill(Color.WHITE);
        priceLabel.setStyle("-fx-text-fill: white;");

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

        List<String> unpackaged = cartItems.stream()
                .filter(ci -> !ci.hasPackaging())
                .map(CartItem::getName)
                .collect(Collectors.toList());

        if (!unpackaged.isEmpty()) {
            StringBuilder msg = new StringBuilder(
                    "⚠️  Please select packaging for all items before placing the order.\n\n" +
                            "Missing packaging:\n");
            unpackaged.forEach(n -> msg.append("  • ").append(n).append("\n"));
            Alert a = new Alert(Alert.AlertType.WARNING);
            a.setTitle("Packaging Required");
            a.setHeaderText("All items must have packaging selected!");
            a.setContentText(msg.toString());
            a.showAndWait();
            return;
        }

        String phone = (phoneNumberField != null) ? phoneNumberField.getText().trim() : "";
        if (!phone.isEmpty() && phone.length() != 11) {
            new Alert(Alert.AlertType.WARNING,
                    "Phone number must be exactly 11 digits (e.g. 09XXXXXXXXX).").show();
            return;
        }

        String location     = (locationField != null) ? locationField.getText().trim() : "";
        String deliveryTime = selectedDeliveryTime;
        String notes        = orderNotesField.getText().trim();
        double total        = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        boolean isCash      = cashRadio.isSelected();
        String paymentMethod = isCash ? "Cash" : "GCash";

        double amountReceived = 0;
        double changeAmount   = 0;
        String gcashReference = "";

        if (isCash) {
            String receivedText = amountReceivedField.getText().trim();
            if (receivedText.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Please enter the amount received.").show();
                return;
            }
            try {
                amountReceived = Double.parseDouble(receivedText);
            } catch (NumberFormatException e) {
                new Alert(Alert.AlertType.WARNING, "Amount received must be a valid number.").show();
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
                new Alert(Alert.AlertType.WARNING, "Please enter the GCash reference number.").show();
                return;
            }
        }

        List<String> menuItemNames = cartItems.stream()
                .map(CartItem::getName)
                .collect(Collectors.toList());
        try {
            InventoryDAO inventoryDAO = new InventoryDAO();
            List<String> lowStock = inventoryDAO.getLowStockIngredientsForMenuItems(menuItemNames);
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

        StringBuilder summary = new StringBuilder("Order Summary:\n\n");
        summary.append("Customer : ").append(customerName).append("\n");
        if (!phone.isEmpty())        summary.append("Phone    : ").append(phone).append("\n");
        if (!location.isEmpty())     summary.append("Location : ").append(location).append("\n");
        if (!deliveryTime.isEmpty()) summary.append("Time     : ").append(deliveryTime).append("\n");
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
        final String finalPhone          = phone;
        final String finalLocation       = location;
        final String finalDeliveryTime   = deliveryTime;

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                int orderId = OrderDAO.saveOrder(
                        cartItems, total, customerName, notes,
                        paymentMethod, finalGcashRef,
                        finalAmountReceived, finalChangeAmount,
                        finalPhone, finalLocation, finalDeliveryTime);

                if (orderId > 0) {
                    lastOrderId = orderId; // store for receipt / invoice
                    lastInvoiceNumber = OrderDAO.getInvoiceNumber(orderId); // store invoice number too

                    // ── Snapshot everything BEFORE the cart/fields are cleared below.
                    // This is what makes printing the ACTUAL saved order possible afterward.
                    lastOrderItems.clear();
                    lastOrderItems.addAll(cartItems);
                    lastOrderTotal           = total;
                    lastOrderCustomerName    = customerName;
                    lastOrderNotes           = notes;
                    lastOrderPaymentMethod   = paymentMethod;
                    lastOrderGcashRef        = finalGcashRef;
                    lastOrderPhone           = finalPhone;
                    lastOrderLocation        = finalLocation;
                    lastOrderDeliveryTime    = finalDeliveryTime;
                    lastOrderAmountReceived  = finalAmountReceived;
                    lastOrderChangeAmount    = finalChangeAmount;
                    lastOrderDateTime        = LocalDateTime.now();

                    cartItems.clear();
                    updateTotal();
                    customerNameField.clear();
                    orderNotesField.clear();
                    if (phoneNumberField != null) phoneNumberField.clear();
                    if (locationField != null)    locationField.clear();
                    selectedDeliveryTime = "";
                    if (timePickerBtn != null) {
                        timePickerBtn.setText("🕐  Select Time  ▾");
                        timePickerBtn.setStyle(
                                "-fx-background-color: #e5e7eb; -fx-text-fill: #374151; " +
                                        "-fx-font-weight: bold; -fx-font-size: 13px; " +
                                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 14;");
                    }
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
                    if (lastInvoiceNumber != null)
                        successMsg += "\nInvoice #: " + lastInvoiceNumber;
                    successMsg += "\n\nInventory will be deducted when the order is marked Complete." +
                            "\n\nWould you like to print the receipt or invoice now?";

                    Alert success = new Alert(Alert.AlertType.CONFIRMATION);
                    success.setTitle("Success");
                    success.setHeaderText("Order Placed!");
                    success.setContentText(successMsg);

                    ButtonType printReceiptBtn = new ButtonType("Print Receipt");
                    ButtonType printInvoiceBtn = new ButtonType("Print Invoice");
                    ButtonType closeOnlyBtn    = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
                    success.getButtonTypes().setAll(printReceiptBtn, printInvoiceBtn, closeOnlyBtn);

                    success.showAndWait().ifPresent(btn -> {
                        if (btn == printReceiptBtn) {
                            printLastOrderReceipt();
                        } else if (btn == printInvoiceBtn) {
                            printLastOrderInvoice();
                        }
                    });
                } else {
                    new Alert(Alert.AlertType.ERROR, "Failed to save order. Please try again.").show();
                }
            }
        });
    }

    // ── Print Receipt — Preview + Print (pure JavaFX, no WebView) ─────────────

    @FXML
    private void handlePrintReceipt() {
        if (!cartItems.isEmpty()) {
            printReceiptFromCurrentCart();
        } else if (lastOrderId > 0 && !lastOrderItems.isEmpty()) {
            // Cart was cleared after placing an order — reprint the real saved order instead.
            printLastOrderReceipt();
        } else {
            new Alert(Alert.AlertType.WARNING, "Cart is empty! Nothing to print.").show();
        }
    }

    /** Builds a receipt PREVIEW from whatever is currently in the cart (not yet saved). */
    private void printReceiptFromCurrentCart() {
        String customerName = customerNameField.getText().trim();
        if (customerName.isEmpty()) {
            new Alert(Alert.AlertType.WARNING,
                    "Please enter the customer name before printing.").show();
            return;
        }

        double total     = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        String notes     = orderNotesField.getText().trim();
        String phone     = (phoneNumberField != null) ? phoneNumberField.getText().trim() : "";
        String loc       = (locationField != null) ? locationField.getText().trim() : "";
        boolean isCash   = cashRadio.isSelected();
        String paymentMethod = isCash ? "Cash" : "GCash";

        double amountReceived = 0;
        double changeAmount   = 0;
        String gcashRef       = "";

        if (isCash) {
            try { amountReceived = Double.parseDouble(amountReceivedField.getText().trim()); }
            catch (Exception ignored) {}
            changeAmount = Math.max(0, amountReceived - total);
        } else {
            gcashRef = gcashReferenceField.getText().trim();
        }

        VBox receiptNode = buildReceiptNode(
                "PREVIEW", "PREVIEW", customerName, total, notes, paymentMethod,
                amountReceived, changeAmount, gcashRef, phone, loc,
                selectedDeliveryTime, LocalDateTime.now(), cartItems);

        showPrintableDocument(receiptNode, "Receipt Preview (Unsaved Order)", 480);
    }

    /** Reprints the receipt for the most recently PLACED order, with its real ID + invoice #. */
    private void printLastOrderReceipt() {
        if (lastOrderId <= 0 || lastOrderItems.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "No completed order available to print yet.").show();
            return;
        }
        VBox receiptNode = buildReceiptNode(
                String.valueOf(lastOrderId),
                lastInvoiceNumber != null ? lastInvoiceNumber : "N/A",
                lastOrderCustomerName, lastOrderTotal, lastOrderNotes, lastOrderPaymentMethod,
                lastOrderAmountReceived, lastOrderChangeAmount, lastOrderGcashRef,
                lastOrderPhone, lastOrderLocation, lastOrderDeliveryTime,
                lastOrderDateTime, lastOrderItems);

        showPrintableDocument(receiptNode, "Receipt — Order #" + lastOrderId, 480);
    }

    /**
     * Builds the receipt as a plain JavaFX node tree (VBox/GridPane/Label),
     * matching the Zeny's and Kids Cuisine receipt format.
     */
    private VBox buildReceiptNode(String orderId, String invoiceNumber,
                                  String customerName, double total, String notes,
                                  String paymentMethod, double amountReceived,
                                  double changeAmount, String gcashRef,
                                  String phone, String loc,
                                  String deliveryTime, LocalDateTime orderDateTime,
                                  List<CartItem> items) {

        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("hh:mm a");
        String dateStr = orderDateTime.format(dateFmt);
        String timeStr = orderDateTime.format(timeFmt);

        VBox receipt = new VBox(6);
        receipt.setPadding(new Insets(24, 28, 24, 28));
        receipt.setPrefWidth(480);
        receipt.setMaxWidth(480);
        receipt.setStyle("-fx-background-color: white;");

        // ── HEADER ────────────────────────────────────────────────────────────
        VBox header = new VBox(2);
        header.setAlignment(Pos.CENTER);

        Label bizName = new Label(BIZ_NAME);
        bizName.setFont(Font.font("System", FontWeight.BOLD, 18));

        Label bizAddr = new Label(BIZ_ADDRESS);
        bizAddr.setFont(Font.font("System", FontWeight.BOLD, 12));

        Label bizContact = new Label(BIZ_PHONE + "\n" + BIZ_WEBSITE);
        bizContact.setFont(Font.font("System", FontWeight.BOLD, 12));
        bizContact.setTextAlignment(TextAlignment.CENTER);
        bizContact.setStyle("-fx-padding: 6 0 0 0;");

        header.getChildren().addAll(bizName, bizAddr, bizContact);
        receipt.getChildren().add(header);
        receipt.getChildren().add(solidDivider(480));

        // ── ORDER META ────────────────────────────────────────────────────────
        HBox orderMeta = new HBox();
        orderMeta.setAlignment(Pos.CENTER);
        Label orderIdLbl = boldLabel("Order ID: " + orderId, 13);
        Label invoiceLbl = boldLabel("Invoice: " + invoiceNumber, 13);
        Region metaSpacer = new Region();
        HBox.setHgrow(metaSpacer, Priority.ALWAYS);
        orderMeta.getChildren().addAll(orderIdLbl, metaSpacer, invoiceLbl);
        receipt.getChildren().add(orderMeta);
        receipt.getChildren().add(solidDivider(480));

        // ── DATE / TIME ───────────────────────────────────────────────────────
        HBox dateTimeRow = new HBox();
        dateTimeRow.setAlignment(Pos.CENTER);
        Label dateLbl = boldLabel("Date: " + dateStr, 14);
        Label timeLbl = boldLabel("Time: " + timeStr, 14);
        Region dtSpacer = new Region();
        HBox.setHgrow(dtSpacer, Priority.ALWAYS);
        dateTimeRow.getChildren().addAll(dateLbl, dtSpacer, timeLbl);
        receipt.getChildren().add(dateTimeRow);

        // ── CUSTOMER / DELIVERY INFO ─────────────────────────────────────────
        receipt.getChildren().add(infoRow("Customer:", customerName, true));
        if (!phone.isEmpty())        receipt.getChildren().add(infoRow("Phone:", phone, false));
        if (!loc.isEmpty())          receipt.getChildren().add(infoRow("Delivery Address:", loc, false));
        if (!deliveryTime.isEmpty()) receipt.getChildren().add(infoRow("Delivery Time:", deliveryTime, false));

        receipt.getChildren().add(dashedDivider(480));

        // ── ORDER DETAILS TABLE ──────────────────────────────────────────────
        Label sectionLabel = boldLabel("Order Details:", 13);
        sectionLabel.setMaxWidth(Double.MAX_VALUE);
        sectionLabel.setAlignment(Pos.CENTER);
        receipt.getChildren().add(sectionLabel);

        GridPane table = new GridPane();
        table.setHgap(6);
        table.setVgap(3);
        ColumnConstraints itemCol = new ColumnConstraints();
        itemCol.setPercentWidth(58);
        ColumnConstraints qtyCol = new ColumnConstraints();
        qtyCol.setPercentWidth(20);
        qtyCol.setHalignment(HPos.CENTER);
        ColumnConstraints amtCol = new ColumnConstraints();
        amtCol.setPercentWidth(22);
        amtCol.setHalignment(HPos.RIGHT);
        table.getColumnConstraints().addAll(itemCol, qtyCol, amtCol);

        Label thItem = boldLabel("Item", 12);
        Label thQty  = boldLabel("Qty", 12);
        Label thAmt  = boldLabel("Amount", 12);
        table.addRow(0, thItem, thQty, thAmt);

        int row = 1;
        for (CartItem ci : items) {
            Label nameLbl = new Label(ci.getName());
            nameLbl.setFont(Font.font("System", 12));
            nameLbl.setWrapText(true);

            Label qtyLbl = new Label(String.valueOf(ci.getQuantity()));
            qtyLbl.setFont(Font.font("System", 12));

            Label amtLbl = boldLabel(String.format("%.2f", ci.getSubtotal()), 12);

            table.addRow(row++, nameLbl, qtyLbl, amtLbl);

            if (ci.hasPackaging()) {
                for (SelectedPackaging sp : ci.getSelectedPackaging()) {
                    Label pkgLbl = new Label("    + " + sp.getName() +
                            " (" + (int) sp.getQuantity() + " " + sp.getUnit() + ")");
                    pkgLbl.setFont(Font.font("System", 11));
                    pkgLbl.setStyle("-fx-text-fill: #444;");
                    table.addRow(row++, pkgLbl);
                }
            }
        }
        receipt.getChildren().add(table);
        receipt.getChildren().add(solidDivider(480));

        // ── TOTAL ────────────────────────────────────────────────────────────
        HBox totalRow = new HBox();
        totalRow.setAlignment(Pos.CENTER_RIGHT);
        Label totalLbl = boldLabel("Total:  " + String.format("%.2f", total), 14);
        totalRow.getChildren().add(totalLbl);
        receipt.getChildren().add(totalRow);
        receipt.getChildren().add(solidDivider(480));

        // ── PAYMENT ──────────────────────────────────────────────────────────
        boolean isCash = "Cash".equalsIgnoreCase(paymentMethod);
        if (isCash) {
            receipt.getChildren().add(rightAlignedRow("Received:", String.format("%.2f", amountReceived)));
            receipt.getChildren().add(rightAlignedRow("Change:", String.format("%.2f", changeAmount)));
        } else {
            Label gcashLbl = new Label("GCash Reference: " + gcashRef);
            gcashLbl.setFont(Font.font("System", 11));
            gcashLbl.setMaxWidth(Double.MAX_VALUE);
            gcashLbl.setAlignment(Pos.CENTER);
            receipt.getChildren().add(gcashLbl);
        }

        if (!notes.isEmpty()) {
            Label notesLbl = new Label("Note: " + notes);
            notesLbl.setFont(Font.font("System", 11));
            notesLbl.setStyle("-fx-text-fill: #555;");
            notesLbl.setWrapText(true);
            receipt.getChildren().add(notesLbl);
        }

        receipt.getChildren().add(solidDivider(480));

        // ── PAYMENT METHOD ───────────────────────────────────────────────────
        receipt.getChildren().add(infoRow("Payment Method:", paymentMethod, true));
        if (!gcashRef.isEmpty()) {
            receipt.getChildren().add(infoRow("Reference:", gcashRef, false));
        }

        receipt.getChildren().add(solidDivider(480));

        // ── BIR DISCLAIMER ───────────────────────────────────────────────────
        VBox birBox = new VBox(2);
        birBox.setAlignment(Pos.CENTER);
        Label birTitle = boldLabel("Note: NOT VALID FOR BIR /\nTAX PURPOSES.", 14);
        birTitle.setTextAlignment(TextAlignment.CENTER);
        Label birSub = new Label("This document is not a BIR-Authorized sales Invoice");
        birSub.setFont(Font.font("System", 11));
        birSub.setStyle("-fx-text-fill: #333;");
        birBox.getChildren().addAll(birTitle, birSub);
        receipt.getChildren().add(birBox);

        receipt.getChildren().add(dashedDivider(480));

        // ── FOOTER ───────────────────────────────────────────────────────────
        VBox footer = new VBox(3);
        footer.setAlignment(Pos.CENTER);
        Label contact1 = smallLabel("If you have any questions about this invoice, please contact");
        Label contact2 = smallLabel(BIZ_CONTACT_NAME + ", Phone " + BIZ_CONTACT_PHONE + ", " + BIZ_CONTACT_EMAIL);
        Label thankYou = boldLabel("Thank You For Your Ordering!", 13);
        footer.getChildren().addAll(contact1, contact2, thankYou);
        receipt.getChildren().add(footer);

        return receipt;
    }

    // ── Sales Invoice — Preview + Print/Save PDF (pure JavaFX, no WebView) ────

    @FXML
    private void handleGenerateInvoice() {
        if (!cartItems.isEmpty()) {
            printInvoiceFromCurrentCart();
        } else if (lastOrderId > 0 && !lastOrderItems.isEmpty()) {
            // Cart was cleared after placing an order — reprint the real saved order instead.
            printLastOrderInvoice();
        } else {
            new Alert(Alert.AlertType.WARNING, "Cart is empty! Nothing to invoice.").show();
        }
    }

    /** Builds a sales-invoice PREVIEW from whatever is currently in the cart (not yet saved). */
    private void printInvoiceFromCurrentCart() {
        String customerName = customerNameField.getText().trim();
        if (customerName.isEmpty()) {
            new Alert(Alert.AlertType.WARNING,
                    "Please enter the customer name before generating the invoice.").show();
            return;
        }

        double total  = cartItems.stream().mapToDouble(CartItem::getSubtotal).sum();
        String phone  = (phoneNumberField != null) ? phoneNumberField.getText().trim() : "";
        String loc    = (locationField != null) ? locationField.getText().trim() : "";
        boolean isCash = cashRadio.isSelected();
        String paymentMethod = isCash ? "Cash" : "GCash";

        String reference;
        if (isCash) {
            reference = "-";
        } else {
            String ref = gcashReferenceField.getText().trim();
            reference = ref.isEmpty() ? "-" : ref;
        }

        VBox invoiceNode = buildSalesInvoiceNode(
                "PREVIEW", "PREVIEW", customerName, phone, loc,
                selectedDeliveryTime, paymentMethod, reference,
                total, LocalDateTime.now(), cartItems);

        showPrintableDocument(invoiceNode, "Sales Invoice Preview (Unsaved Order)", 960);
    }

    /** Reprints the invoice for the most recently PLACED order, with its real ID + invoice #. */
    private void printLastOrderInvoice() {
        if (lastOrderId <= 0 || lastOrderItems.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "No completed order available to invoice yet.").show();
            return;
        }

        String reference = "Cash".equalsIgnoreCase(lastOrderPaymentMethod)
                ? "-"
                : (lastOrderGcashRef == null || lastOrderGcashRef.isEmpty() ? "-" : lastOrderGcashRef);

        VBox invoiceNode = buildSalesInvoiceNode(
                String.valueOf(lastOrderId),
                lastInvoiceNumber != null ? lastInvoiceNumber : "N/A",
                lastOrderCustomerName, lastOrderPhone, lastOrderLocation,
                lastOrderDeliveryTime, lastOrderPaymentMethod, reference,
                lastOrderTotal, lastOrderDateTime, lastOrderItems);

        showPrintableDocument(invoiceNode, "Sales Invoice — Order #" + lastOrderId, 960);
    }

    /**
     * Builds the Sales Invoice as a plain JavaFX node tree, matching the
     * "Provisional Invoice" layout (business header, Bill To / Order Details,
     * itemized table, total box, BIR disclaimer, footer).
     */
    private VBox buildSalesInvoiceNode(String orderId, String invoiceNumber,
                                       String customerName, String phone, String loc,
                                       String deliveryTime, String paymentMethod, String reference,
                                       double total, LocalDateTime dateTime,
                                       List<CartItem> items) {

        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("hh:mm a");
        String dateStr = dateTime.format(dateFmt);
        String timeStr = dateTime.format(timeFmt);

        double pageWidth = 960;

        VBox invoice = new VBox(14);
        invoice.setPadding(new Insets(30, 40, 30, 40));
        invoice.setPrefWidth(pageWidth);
        invoice.setMaxWidth(pageWidth);
        invoice.setStyle("-fx-background-color: white;");

        // ── TITLE ────────────────────────────────────────────────────────────
        Label docTitle = new Label("Provisional Invoice");
        docTitle.setFont(Font.font("Serif", FontWeight.BOLD, 30));
        docTitle.setMaxWidth(Double.MAX_VALUE);
        docTitle.setAlignment(Pos.CENTER);
        invoice.getChildren().add(docTitle);

        // ── BUSINESS INFO (left) + INVOICE META (right) ────────────────────
        HBox topRow = new HBox(30);

        VBox bizBox = new VBox(6);
        Label bizNameLbl = new Label(BIZ_NAME);
        bizNameLbl.setFont(Font.font("Serif", FontWeight.BOLD, 24));
        bizNameLbl.setTextFill(Color.web("#c9973b"));
        bizBox.getChildren().add(bizNameLbl);
        bizBox.getChildren().add(labelValueRow("Address:", BIZ_ADDRESS));
        bizBox.getChildren().add(labelValueRow("Phone:", BIZ_PHONE));
        bizBox.getChildren().add(labelValueRow("Website:", BIZ_WEBSITE));
        HBox.setHgrow(bizBox, Priority.ALWAYS);

        GridPane metaGrid = new GridPane();
        metaGrid.setHgap(20);
        metaGrid.setVgap(6);
        ColumnConstraints metaLabelCol = new ColumnConstraints();
        metaLabelCol.setHalignment(HPos.RIGHT);
        ColumnConstraints metaValueCol = new ColumnConstraints();
        metaValueCol.setHalignment(HPos.LEFT);
        metaGrid.getColumnConstraints().addAll(metaLabelCol, metaValueCol);

        int mRow = 0;
        metaGrid.addRow(mRow++, plainLabel("Date:", 12), boldLabel(dateStr, 12));
        metaGrid.addRow(mRow++, plainLabel("Order ID:", 12), boldLabel("#" + orderId, 12));
        metaGrid.addRow(mRow++, plainLabel("Invoice #:", 12), boldLabel(invoiceNumber, 12));
        metaGrid.addRow(mRow++, plainLabel("Payment Method:", 12), boldLabel(paymentMethod, 12));
        metaGrid.addRow(mRow++, plainLabel("Payment Reference:", 12), boldLabel(reference, 12));

        topRow.getChildren().addAll(bizBox, metaGrid);
        invoice.getChildren().add(topRow);

        // ── BILL TO / ORDER DETAILS BARS ────────────────────────────────────
        HBox barsRow = new HBox(20);

        VBox billToBox = new VBox(6);
        billToBox.getChildren().add(grayBar("Bill To:", pageWidth / 2 - 10));
        billToBox.getChildren().add(labelValueRow("Name:", customerName));
        billToBox.getChildren().add(labelValueRow("Phone:", phone.isEmpty() ? "-" : phone));
        billToBox.getChildren().add(labelValueRow("Location:", loc.isEmpty() ? "-" : loc));
        HBox.setHgrow(billToBox, Priority.ALWAYS);

        VBox orderDetailsBox = new VBox(6);
        orderDetailsBox.getChildren().add(grayBar("Order Details:", pageWidth / 2 - 10));
        orderDetailsBox.getChildren().add(labelValueRow("Date of Delivery:", dateStr));
        orderDetailsBox.getChildren().add(labelValueRow("Time of Delivery:", deliveryTime.isEmpty() ? "-" : deliveryTime));
        orderDetailsBox.getChildren().add(labelValueRow("Location of Delivery:", loc.isEmpty() ? "-" : loc));
        HBox.setHgrow(orderDetailsBox, Priority.ALWAYS);

        barsRow.getChildren().addAll(billToBox, orderDetailsBox);
        invoice.getChildren().add(barsRow);

        // ── ITEM TABLE ───────────────────────────────────────────────────────
        GridPane itemTable = new GridPane();
        itemTable.setHgap(10);
        itemTable.setVgap(6);

        ColumnConstraints cNo   = new ColumnConstraints(); cNo.setPercentWidth(6);  cNo.setHalignment(HPos.CENTER);
        ColumnConstraints cDesc = new ColumnConstraints(); cDesc.setPercentWidth(44);
        ColumnConstraints cQty  = new ColumnConstraints(); cQty.setPercentWidth(12); cQty.setHalignment(HPos.CENTER);
        ColumnConstraints cUnit = new ColumnConstraints(); cUnit.setPercentWidth(16); cUnit.setHalignment(HPos.RIGHT);
        ColumnConstraints cTot  = new ColumnConstraints(); cTot.setPercentWidth(22); cTot.setHalignment(HPos.RIGHT);
        itemTable.getColumnConstraints().addAll(cNo, cDesc, cQty, cUnit, cTot);

        // Header row with gray background
        Label hNo   = tableHeaderLabel("Item");
        Label hDesc = tableHeaderLabel("Description:");
        Label hQty  = tableHeaderLabel("Qty");
        Label hUnit = tableHeaderLabel("Unit Price");
        Label hTot  = tableHeaderLabel("Total");
        itemTable.addRow(0, hNo, hDesc, hQty, hUnit, hTot);
        GridPane.setColumnSpan(hDesc, 1);
        for (Label h : List.of(hNo, hDesc, hQty, hUnit, hTot)) {
            h.setMaxWidth(Double.MAX_VALUE);
        }
        RowConstraints headerRowConstraints = new RowConstraints();
        headerRowConstraints.setMinHeight(30);
        itemTable.getRowConstraints().add(headerRowConstraints);

        int itemRow = 1;
        int itemNo = 1;
        for (CartItem ci : items) {
            Label noLbl   = new Label(String.valueOf(itemNo++));
            Label descLbl = new Label(ci.getName());
            descLbl.setWrapText(true);
            Label qtyLbl  = new Label(String.valueOf(ci.getQuantity()));
            Label unitLbl = new Label(String.format("%.0f", ci.getPrice()));
            Label totLbl  = new Label(String.format("%.0f", ci.getSubtotal()));

            for (Label l : List.of(noLbl, descLbl, qtyLbl, unitLbl, totLbl)) {
                l.setFont(Font.font("System", 12));
            }
            itemTable.addRow(itemRow++, noLbl, descLbl, qtyLbl, unitLbl, totLbl);

            if (ci.hasPackaging()) {
                for (SelectedPackaging sp : ci.getSelectedPackaging()) {
                    Label pkgLbl = new Label("    + " + sp.getName() +
                            " (" + (int) sp.getQuantity() + " " + sp.getUnit() + ")");
                    pkgLbl.setFont(Font.font("System", 10));
                    pkgLbl.setStyle("-fx-text-fill: #555;");
                    itemTable.add(pkgLbl, 1, itemRow++);
                }
            }
        }

        VBox tableWrapper = new VBox(itemTable);
        tableWrapper.setStyle("-fx-border-color:#111111; -fx-border-width:1;");
        tableWrapper.setPadding(new Insets(4));
        invoice.getChildren().add(tableWrapper);

        // ── NOTE (left) + TOTAL BOX (right) ─────────────────────────────────
        HBox bottomRow = new HBox(30);
        bottomRow.setAlignment(Pos.TOP_LEFT);

        VBox noteBox = new VBox(2);
        Label birTitle = boldLabel("Note: NOT VALID FOR BIR / TAX PURPOSES.", 14);
        Label birSub = smallLabel("This document is not a BIR-Authorized sales Invoice");
        noteBox.getChildren().addAll(birTitle, birSub);
        HBox.setHgrow(noteBox, Priority.ALWAYS);

        HBox totalBox = new HBox();
        totalBox.setAlignment(Pos.CENTER_RIGHT);
        totalBox.setSpacing(10);
        Label totalCaption = boldLabel("Total:", 13);
        Label totalValue = boldLabel(String.format("₱ %,.2f", total), 14);
        totalValue.setStyle("-fx-border-color:#111111; -fx-border-width:1.5; -fx-padding:4 14;");
        totalBox.getChildren().addAll(totalCaption, totalValue);

        bottomRow.getChildren().addAll(noteBox, totalBox);
        invoice.getChildren().add(bottomRow);

        // ── PAYABLE TO ───────────────────────────────────────────────────────
        HBox payableRow = new HBox();
        payableRow.setAlignment(Pos.CENTER_RIGHT);
        VBox payableBox = new VBox(2);
        payableBox.setAlignment(Pos.CENTER_RIGHT);
        Label payableLine1 = smallLabel("Make all checks payable to");
        Label payableLine2 = boldLabel(BIZ_NAME, 12);
        payableBox.getChildren().addAll(payableLine1, payableLine2);
        payableRow.getChildren().add(payableBox);
        invoice.getChildren().add(payableRow);

        // ── FOOTER ───────────────────────────────────────────────────────────
        VBox footer = new VBox(3);
        footer.setAlignment(Pos.CENTER);
        Label contact1 = smallLabel("If you have any questions about this invoice, please contact");
        Label contact2 = smallLabel(BIZ_CONTACT_NAME + ", Phone " + BIZ_CONTACT_PHONE + ", " + BIZ_CONTACT_EMAIL);
        Label thankYou = boldLabel("Thank You For Your Ordering!", 13);
        footer.getChildren().addAll(contact1, contact2, thankYou);
        invoice.getChildren().add(footer);

        return invoice;
    }

    // ── Shared preview / print / "save as PDF" window ──────────────────────

    /**
     * Opens a preview window for any printable JavaFX node (Receipt or Sales
     * Invoice). The Print button opens the OS print dialog, which on macOS and
     * Windows includes a built-in "Save as PDF" / "Microsoft Print to PDF"
     * option — this is how PDF generation is achieved without extra libraries
     * or the javafx.web module.
     */
    private void showPrintableDocument(Region documentNode, String windowTitle, double prefContentWidth) {

        Stage previewStage = new Stage();
        previewStage.initModality(Modality.APPLICATION_MODAL);
        previewStage.setTitle(windowTitle);
        previewStage.setResizable(true);

        ScrollPane scrollPane = new ScrollPane(documentNode);
        scrollPane.setFitToWidth(prefContentWidth <= 600);
        scrollPane.setStyle("-fx-background: #e5e7eb; -fx-background-color: #e5e7eb;");
        scrollPane.setPrefWidth(Math.min(prefContentWidth + 60, 1040));
        scrollPane.setPrefHeight(800);

        Button printBtn = new Button("🖨  Print / Save as PDF");
        printBtn.setStyle(
                "-fx-background-color: #1d1d1d; -fx-text-fill: white; " +
                        "-fx-font-size: 14px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 10 28;");
        printBtn.setOnAction(e -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                new Alert(Alert.AlertType.ERROR, "No printer found on this system.").show();
                return;
            }

            Printer printer = job.getPrinter();
            PageLayout pageLayout = printer.createPageLayout(
                    Paper.A4,
                    PageOrientation.PORTRAIT,
                    Printer.MarginType.DEFAULT);
            job.getJobSettings().setPageLayout(pageLayout);

            Stage ownerStage = (Stage) printBtn.getScene().getWindow();
            if (job.showPrintDialog(ownerStage)) {
                double scaleX = pageLayout.getPrintableWidth() / documentNode.getBoundsInParent().getWidth();
                if (scaleX > 0 && scaleX < 1) {
                    documentNode.getTransforms().add(new javafx.scene.transform.Scale(scaleX, scaleX));
                }

                boolean printed = job.printPage(documentNode);

                if (printed) {
                    job.endJob();
                    previewStage.close();
                    Alert ok = new Alert(Alert.AlertType.INFORMATION);
                    ok.setTitle("Done");
                    ok.setHeaderText(null);
                    ok.setContentText("Document sent successfully!\n\n" +
                            "Tip: choose \"Save as PDF\" (macOS) or \"Microsoft Print to PDF\" (Windows) " +
                            "in the print dialog's printer list to save a PDF file instead of printing on paper.");
                    ok.showAndWait();
                } else {
                    new Alert(Alert.AlertType.ERROR, "Printing failed. Please try again.").show();
                }
            }
        });

        Button closeBtn = new Button("✕  Close");
        closeBtn.setStyle(
                "-fx-background-color: #e5e7eb; -fx-text-fill: #374151; " +
                        "-fx-font-size: 13px; -fx-background-radius: 8; " +
                        "-fx-cursor: hand; -fx-padding: 10 20;");
        closeBtn.setOnAction(e -> previewStage.close());

        HBox btnRow = new HBox(12, printBtn, closeBtn);
        btnRow.setAlignment(Pos.CENTER);
        btnRow.setPadding(new Insets(12, 16, 16, 16));
        btnRow.setStyle("-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb; -fx-border-width: 1 0 0 0;");

        VBox root = new VBox(scrollPane, btnRow);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        Scene scene = new Scene(root, Math.min(prefContentWidth + 60, 1040), 860);
        previewStage.setScene(scene);
        previewStage.show();
    }

    // ── Shared small builder helpers ────────────────────────────────────────

    private Label boldLabel(String text, double size) {
        Label l = new Label(text);
        l.setFont(Font.font("System", FontWeight.BOLD, size));
        return l;
    }

    private Label plainLabel(String text, double size) {
        Label l = new Label(text);
        l.setFont(Font.font("System", size));
        return l;
    }

    private Label smallLabel(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("System", 11));
        l.setStyle("-fx-text-fill: #333;");
        return l;
    }

    private HBox infoRow(String label, String value, boolean boldValue) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.setFont(Font.font("System", 12));
        Label v = boldValue ? boldLabel(value, 12) : new Label(value);
        if (!boldValue) v.setFont(Font.font("System", 12));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().addAll(l, spacer, v);
        return row;
    }

    private HBox labelValueRow(String label, String value) {
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.setFont(Font.font("System", 12));
        Label v = boldLabel(value, 12);
        v.setWrapText(true);
        row.getChildren().addAll(l, v);
        return row;
    }

    private HBox rightAlignedRow(String label, String value) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_RIGHT);
        Label l = new Label(label + "  ");
        l.setFont(Font.font("System", 13));
        Label v = boldLabel(value, 13);
        row.getChildren().addAll(l, v);
        return row;
    }

    private Label grayBar(String text, double width) {
        Label bar = new Label(text);
        bar.setFont(Font.font("System", FontWeight.BOLD, 13));
        bar.setTextFill(Color.WHITE);
        bar.setStyle("-fx-background-color:#9ca3af;");
        bar.setPadding(new Insets(6, 10, 6, 10));
        bar.setPrefWidth(width);
        bar.setMaxWidth(width);
        return bar;
    }

    private Label tableHeaderLabel(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("System", FontWeight.BOLD, 12));
        l.setTextFill(Color.WHITE);
        l.setStyle("-fx-background-color:#9ca3af;");
        l.setPadding(new Insets(6, 6, 6, 6));
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER_LEFT);
        return l;
    }

    private Line solidDivider(double width) {
        Line line = new Line(0, 0, width, 0);
        line.setStrokeWidth(2);
        line.setStroke(Color.web("#111111"));
        return line;
    }

    private Line dashedDivider(double width) {
        Line line = new Line(0, 0, width, 0);
        line.setStrokeWidth(2);
        line.setStroke(Color.web("#555555"));
        line.getStrokeDashArray().addAll(4.0, 4.0);
        return line;
    }
}