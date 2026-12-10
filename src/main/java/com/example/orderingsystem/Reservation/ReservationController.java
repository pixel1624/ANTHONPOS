package com.example.orderingsystem.Reservation;

import java.util.ArrayList;
import java.util.Map;

import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Printing.DocumentContext;
import com.example.orderingsystem.Printing.DocumentPrinter;
import com.example.orderingsystem.Printing.ReceiptItem;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;

import javafx.geometry.Insets;
import javafx.scene.control.SpinnerValueFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;

import com.example.orderingsystem.Inventory.Packaging;
import com.example.orderingsystem.Inventory.PackagingDAO;

public class ReservationController {

    @FXML private ComboBox<String> typeComboBox;
    @FXML private Button eventTypeButton;
    @FXML private Button foodTypeButton;

    // Event form fields
    @FXML private VBox eventForm;
    @FXML private TextField eventNameField;
    @FXML private DatePicker eventDatePicker;
    @FXML private TextField eventTimeField;
    @FXML private TextField eventAddressField;
    @FXML private TextField eventContactField;
    @FXML private TextField eventGuestsField;
    @FXML private ComboBox<String> eventPaymentComboBox;
    @FXML private ComboBox<String> eventPaymentfullORdown;
    @FXML private TextField eventAmountPaidField;
    @FXML private Label eventBalanceLabel;
    @FXML private TextField eventPackageField;
    @FXML private TextArea eventNotesField;

    // Food form fields
    @FXML private VBox foodForm;
    @FXML private TextField foodNameField;
    @FXML private DatePicker foodDatePicker;
    @FXML private TextField foodTimeField;
    @FXML private TextField foodAddressField;
    @FXML private TextField foodContactField;
    @FXML private ComboBox<String> foodPaymentComboBox;
    @FXML private ComboBox<String> foodPaymentfullORdown;
    @FXML private TextField foodAmountPaidField;
    @FXML private Label foodBalanceLabel;
    @FXML private TextField foodPackageField;
    @FXML private TextArea foodNotesField;

    @FXML private VBox foodOrderPanel;
    @FXML private VBox packagesListBox;
    @FXML private VBox foodMenuListBox;

    // Dashboard stat labels
    @FXML private Label statTotalLabel;
    @FXML private Label statEventLabel;
    @FXML private Label statFoodLabel;
    @FXML private Label statPendingLabel;

    private final ReservationDAO reservationDAO = new ReservationDAO();
    private int selectedPackageNumber = 0;
    private String selectedPackageName = "";
    private double selectedPackagePrice = 0;
    private String customOrderSummary = "";
    private int selectedPackageMaxGuests = 0;
    private String selectedPackageDishesSummary = "";

    private final Map<Integer, Integer> selectedFoodIdsWithQty = new HashMap<>();
    private final List<ReservationDAO.FoodItem> selectedFoodItemsList = new ArrayList<>();

    // In-line food order state
    private final ObservableList<FoodCartItem> foodCartItems = FXCollections.observableArrayList();
    private TableView<FoodCartItem> foodCartTable;
    private Label foodCartTotalLabel;
    private VBox foodCategoryContainer;
    private VBox foodItemsGrid;
    private Label foodSelectedCategoryLabel;

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^(1[0-2]|0?[1-9]):[0-5]\\d\\s?(AM|PM|am|pm)$");

    private final FoodReservationMenuDAO foodMenuDAO = new FoodReservationMenuDAO();

    // ── Snapshot of the most recently placed EVENT reservation ─────────────
    // Same pattern as OrderController's lastOrder* fields: the form clears
    // right after saving, so this is what lets Print Receipt / Sales Invoice
    // reprint the ACTUAL saved reservation (real ID + invoice #) afterward.
    private int lastEventReservationId = -1;
    private String lastEventInvoiceNumber = null;
    private String lastEventName = "";
    private String lastEventContact = "";
    private String lastEventAddress = "";
    private String lastEventTime = "";
    private String lastEventPackageName = "";
    private double lastEventPrice = 0;
    private String lastEventPaymentMethod = "";
    private String lastEventPaymentType = "";
    private double lastEventAmountPaid = 0;
    private double lastEventBalance = 0;
    private String lastEventNotes = "";
    private String lastEventDishesSummary = "";
    private LocalDateTime lastEventDateTime;

    // ── Snapshot of the most recently placed FOOD reservation ──────────────
    private int lastFoodReservationId = -1;
    private String lastFoodInvoiceNumber = null;
    private String lastFoodName = "";
    private String lastFoodContact = "";
    private String lastFoodAddress = "";
    private String lastFoodTime = "";
    private String lastFoodPaymentMethod = "";
    private String lastFoodPaymentType = "";
    private double lastFoodAmountPaid = 0;
    private double lastFoodBalance = 0;
    private double lastFoodTotal = 0;
    private String lastFoodNotes = "";
    private final List<FoodCartItem> lastFoodItems = new ArrayList<>();
    private LocalDateTime lastFoodDateTime;

    // ── Inner class: food cart item ────────────────────────────────────────
    public static class FoodCartItem {
        private final int foodId;
        private final String name;
        private final double price;
        private int quantity;
        private List<ReservationPackagingItem> selectedPackaging = new ArrayList<>();

        public FoodCartItem(int foodId, String name, double price) {
            this.foodId = foodId;
            this.name = name;
            this.price = price;
            this.quantity = 1;
        }

        public int getFoodId()    { return foodId; }
        public String getName()   { return name; }
        public double getPrice()  { return price; }
        public int getQuantity()  { return quantity; }
        public void setQuantity(int q) { this.quantity = q; }
        public double getSubtotal() { return price * quantity; }

        public List<ReservationPackagingItem> getSelectedPackaging() { return selectedPackaging; }
        public void setSelectedPackaging(List<ReservationPackagingItem> list) {
            this.selectedPackaging = list == null ? new ArrayList<>() : new ArrayList<>(list);
        }
        public boolean hasPackaging() { return !selectedPackaging.isEmpty(); }
    }

    // ── Inner class: packaging selection for a cart item ──────────────────
    public static class ReservationPackagingItem {
        private final Packaging packaging;
        private double quantity;

        public ReservationPackagingItem(Packaging packaging, double quantity) {
            this.packaging = packaging;
            this.quantity = quantity;
        }
        public int getId()                { return packaging.getId(); }
        public String getName()           { return packaging.getName(); }
        public String getUnit()           { return packaging.getUnit(); }
        public double getQuantity()       { return quantity; }
        public void setQuantity(double q) { this.quantity = q; }
    }

    private static class FoodOption {
        int id;
        String name;
        FoodOption(int id, String name) { this.id = id; this.name = name; }
    }

    // ── Initialize ────────────────────────────────────────────────────────
    @FXML
    public void initialize() {
        typeComboBox.getItems().addAll("Event", "Food");
        eventPaymentComboBox.getItems().addAll("Cash", "GCash");
        eventPaymentfullORdown.getItems().addAll("Full", "Down");
        foodPaymentfullORdown.getItems().addAll("Full", "Down");
        foodPaymentComboBox.getItems().addAll("Cash", "GCash");

        stylePaymentCombo(eventPaymentComboBox, null);
        stylePaymentCombo(eventPaymentfullORdown, null);
        stylePaymentCombo(foodPaymentComboBox, null);
        stylePaymentCombo(foodPaymentfullORdown, null);

        eventPaymentComboBox.valueProperty().addListener((obs, oldVal, newVal) -> stylePaymentCombo(eventPaymentComboBox, newVal));
        eventPaymentfullORdown.valueProperty().addListener((obs, oldVal, newVal) -> stylePaymentCombo(eventPaymentfullORdown, newVal));
        foodPaymentComboBox.valueProperty().addListener((obs, oldVal, newVal) -> stylePaymentCombo(foodPaymentComboBox, newVal));
        foodPaymentfullORdown.valueProperty().addListener((obs, oldVal, newVal) -> stylePaymentCombo(foodPaymentfullORdown, newVal));

        populatePackagesList();
        populateFoodMenuList();
        loadDashboardStats();

        typeComboBox.setOnAction(e -> showReservationType(typeComboBox.getValue(), true));

        setupReservationTypeButtons();

        // Food is the default form when the Reservation scene is opened.
        // The hidden ComboBox is retained so all existing validation and save logic stays unchanged.
        typeComboBox.setValue("Food");
        // Build and display the default Food form immediately on the first load.
        // This only runs during controller initialization, so the current selection
        // is still preserved when the already-loaded scene is revisited.
        showReservationType("Food", false);

        setupDatePicker(eventDatePicker);
        setupDatePicker(foodDatePicker);

        // Contact number input guards
        foodContactField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*") || newVal.length() > 11)
                foodContactField.setText(oldVal);
        });
        eventContactField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*") || newVal.length() > 11)
                eventContactField.setText(oldVal);
        });

        // Guest count warning styling
        eventGuestsField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*")) {
                eventGuestsField.setText(oldVal);
                return;
            }
            if (selectedPackageMaxGuests > 0 && !newVal.isEmpty()) {
                try {
                    int guests = Integer.parseInt(newVal);
                    boolean over = guests > selectedPackageMaxGuests;
                    eventGuestsField.setStyle(fieldStyle(over ? "#e74c3c" : "#e5e7eb"));
                } catch (NumberFormatException ignored) {}
            }
        });
    }


    // ── Reservation type buttons ─────────────────────────────────────────────
    @FXML
    private void handleShowEventForm() {
        if (!"Event".equals(typeComboBox.getValue())) typeComboBox.setValue("Event");
        else showReservationType("Event", false);
    }

    @FXML
    private void handleShowFoodForm() {
        if (!"Food".equals(typeComboBox.getValue())) typeComboBox.setValue("Food");
        else showReservationType("Food", false);
    }

    private void showReservationType(String selected, boolean clearCurrentForm) {
        if (selected == null) return;
        if (clearCurrentForm) resetAll();

        boolean showEvent = "Event".equals(selected);
        boolean showFood = "Food".equals(selected);

        if (eventForm != null) {
            eventForm.setVisible(showEvent);
            eventForm.setManaged(showEvent);
        }
        if (foodForm != null) {
            foodForm.setVisible(showFood);
            foodForm.setManaged(showFood);
        }
        if (showFood) buildInlineFoodOrderPanel();
        updateReservationTypeButtonStyles(selected);
    }

    private void setupReservationTypeButtons() {
        if (eventTypeButton != null) {
            eventTypeButton.setOnMouseEntered(e -> eventTypeButton.setStyle(typeButtonStyle("Event", true)));
            eventTypeButton.setOnMouseExited(e -> eventTypeButton.setStyle(
                    typeButtonStyle("Event", "Event".equals(typeComboBox.getValue()))));
        }
        if (foodTypeButton != null) {
            foodTypeButton.setOnMouseEntered(e -> foodTypeButton.setStyle(typeButtonStyle("Food", true)));
            foodTypeButton.setOnMouseExited(e -> foodTypeButton.setStyle(
                    typeButtonStyle("Food", "Food".equals(typeComboBox.getValue()))));
        }
        updateReservationTypeButtonStyles(typeComboBox.getValue());
    }

    private void updateReservationTypeButtonStyles(String selected) {
        if (eventTypeButton != null)
            eventTypeButton.setStyle(typeButtonStyle("Event", "Event".equals(selected)));
        if (foodTypeButton != null)
            foodTypeButton.setStyle(typeButtonStyle("Food", "Food".equals(selected)));
    }

    private String typeButtonStyle(String type, boolean glowing) {
        String background = "Food".equals(type) ? "#00bf63" : "#111111";
        String glow = "Food".equals(type) ? "#00BF63B3" : "#111111B3";
        return "-fx-background-color: " + background + "; " +
                "-fx-text-fill: white; -fx-font-size: 18px; -fx-font-weight: bold; " +
                "-fx-background-radius: 10; -fx-cursor: hand; " +
                (glowing ? "-fx-effect: dropshadow(gaussian, " + glow + ", 18, 0.45, 0, 0);" : "");
    }

    // ── Dashboard stats ────────────────────────────────────────────────────
    private void loadDashboardStats() {
        try (Connection conn = DatabaseConnection.getConnection()) {

            // Total reservations
            try (var ps = conn.prepareStatement("SELECT COUNT(*) FROM Reservation");
                 var rs = ps.executeQuery()) {
                if (rs.next() && statTotalLabel != null)
                    statTotalLabel.setText(String.valueOf(rs.getInt(1)));
            } catch (SQLException ex) {
                ex.printStackTrace();
                if (statTotalLabel != null) statTotalLabel.setText("—");
            }

            // Event reservations
            try (var ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM Reservation WHERE TYPE_OF_RESERVATION = 'Event'");
                 var rs = ps.executeQuery()) {
                if (rs.next() && statEventLabel != null)
                    statEventLabel.setText(String.valueOf(rs.getInt(1)));
            } catch (SQLException ex) {
                ex.printStackTrace();
                if (statEventLabel != null) statEventLabel.setText("—");
            }

            // Food reservations
            try (var ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM Reservation WHERE TYPE_OF_RESERVATION = 'Food'");
                 var rs = ps.executeQuery()) {
                if (rs.next() && statFoodLabel != null)
                    statFoodLabel.setText(String.valueOf(rs.getInt(1)));
            } catch (SQLException ex) {
                ex.printStackTrace();
                if (statFoodLabel != null) statFoodLabel.setText("—");
            }

            // ✅ FIX: date column is TEXT — extract first 10 chars (YYYY-MM-DD) for comparison
            try (var ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM Reservation " +
                            "WHERE SUBSTRING(date FROM 1 FOR 10) >= TO_CHAR(CURRENT_DATE, 'YYYY-MM-DD')");
                 var rs = ps.executeQuery()) {
                if (rs.next() && statPendingLabel != null)
                    statPendingLabel.setText(String.valueOf(rs.getInt(1)));
            } catch (SQLException ex) {
                ex.printStackTrace();
                if (statPendingLabel != null) statPendingLabel.setText("—");
            }

        } catch (SQLException e) {
            e.printStackTrace();
            // Set all to error state gracefully
            if (statTotalLabel != null)   statTotalLabel.setText("—");
            if (statEventLabel != null)   statEventLabel.setText("—");
            if (statFoodLabel != null)    statFoodLabel.setText("—");
            if (statPendingLabel != null) statPendingLabel.setText("—");
        }
    }

    // ── Inline food ordering panel ─────────────────────────────────────────
    private void buildInlineFoodOrderPanel() {
        if (foodOrderPanel == null) return;
        foodOrderPanel.getChildren().clear();
        foodCartItems.clear();

        Map<String, List<FoodReservationMenuDAO.MenuItem>> menuByCategory =
                foodMenuDAO.getMenuByCategory();

        Label header = new Label("Build Your Food Order");
        header.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        foodOrderPanel.getChildren().add(header);

        if (menuByCategory.isEmpty()) {
            Label empty = new Label("No food items available. Please add items in Menu Management first.");
            empty.setStyle("-fx-font-size: 13px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
            foodOrderPanel.getChildren().add(empty);
            return;
        }

        HBox orderLayout = new HBox(12);
        VBox.setVgrow(orderLayout, Priority.ALWAYS);

        // LEFT: Categories — fixed narrow rail, doesn't grow
        VBox categoryPane = new VBox(8);
        categoryPane.setMinWidth(125);
        categoryPane.setPrefWidth(135);
        HBox.setHgrow(categoryPane, Priority.NEVER);
        categoryPane.setStyle(
                "-fx-background-color: #f9fafb; -fx-background-radius: 10; " +
                        "-fx-border-color: #b8bec7; -fx-border-width: 1; -fx-border-radius: 10; -fx-padding: 10;");
        Label catHeader = new Label("Categories");
        catHeader.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
        ScrollPane catScroll = new ScrollPane();
        catScroll.setFitToWidth(true);
        catScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        catScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        foodCategoryContainer = new VBox(6);
        foodCategoryContainer.setFillWidth(true);
        catScroll.setContent(foodCategoryContainer);
        VBox.setVgrow(catScroll, Priority.ALWAYS);
        categoryPane.getChildren().addAll(catHeader, new Separator(), catScroll);

        // CENTER: Food items — takes the lion's share of extra width
        VBox foodPane = new VBox(8);
        foodPane.setMinWidth(300);
        foodPane.setStyle(
                "-fx-background-color: #f9fafb; -fx-background-radius: 10; " +
                        "-fx-border-color: #b8bec7; -fx-border-width: 1; -fx-border-radius: 10; -fx-padding: 10;");
        HBox.setHgrow(foodPane, Priority.ALWAYS);
        foodSelectedCategoryLabel = new Label("Select a category");
        foodSelectedCategoryLabel.setStyle(
                "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");
        ScrollPane foodScroll = new ScrollPane();
        foodScroll.setFitToWidth(true);
        foodScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        foodScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        foodItemsGrid = new VBox(8);
        foodItemsGrid.setPadding(new Insets(4));
        foodScroll.setContent(foodItemsGrid);
        VBox.setVgrow(foodScroll, Priority.ALWAYS);
        foodPane.getChildren().addAll(foodSelectedCategoryLabel, new Separator(), foodScroll);

        // RIGHT: Cart — modest share of extra width, keeps a sensible min/pref
        VBox cartPane = new VBox(8);
        cartPane.setMinWidth(330);
        cartPane.setPrefWidth(370);
        HBox.setHgrow(cartPane, Priority.SOMETIMES);
        cartPane.setStyle(
                "-fx-background-color: #f9fafb; -fx-background-radius: 10; " +
                        "-fx-border-color: #b8bec7; -fx-border-width: 1; -fx-border-radius: 10; -fx-padding: 10;");

        Label cartHeader2 = new Label("Order Items");
        cartHeader2.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #6b7280;");

        foodCartTable = buildFoodCartTable();
        VBox.setVgrow(foodCartTable, Priority.ALWAYS);

        foodCartTotalLabel = new Label("Total: ₱0.00");
        foodCartTotalLabel.setStyle(
                "-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        Button clearCartBtn = new Button("🗑 Clear Cart");
        clearCartBtn.setMaxWidth(Double.MAX_VALUE);
        clearCartBtn.setStyle(
                "-fx-background-color: #fee2e2; -fx-text-fill: #dc2626; " +
                        "-fx-font-size: 12px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 7;");
        clearCartBtn.setOnAction(e -> {
            foodCartItems.clear();
            updateFoodCartTotal();
        });

        cartPane.getChildren().addAll(
                cartHeader2, new Separator(), foodCartTable,
                new Separator(), foodCartTotalLabel, clearCartBtn);

        orderLayout.getChildren().addAll(categoryPane, foodPane, cartPane);
        foodOrderPanel.getChildren().add(orderLayout);
        VBox.setVgrow(orderLayout, Priority.ALWAYS);

        // Populate category buttons
        String[] categories = menuByCategory.keySet().toArray(new String[0]);
        for (String cat : categories) {
            Button catBtn = buildCategoryButton(cat, menuByCategory.get(cat));
            foodCategoryContainer.getChildren().add(catBtn);
        }

        // Auto-select first category
        if (categories.length > 0) {
            loadFoodItemsForCategory(categories[0], menuByCategory.get(categories[0]));
            if (!foodCategoryContainer.getChildren().isEmpty()) {
                Button first = (Button) foodCategoryContainer.getChildren().get(0);
                first.setStyle(categoryActiveStyle());
            }
        }
    }

    private String categoryIdleStyle() {
        return "-fx-background-color: #ffffff; -fx-text-fill: #374151; " +
                "-fx-font-size: 12px; -fx-font-weight: bold; " +
                "-fx-background-radius: 8; -fx-border-color: #e5e7eb; " +
                "-fx-border-radius: 8; -fx-cursor: hand; -fx-padding: 7 10;";
    }

    private String categoryActiveStyle() {
        return "-fx-background-color: #111827; -fx-text-fill: white; " +
                "-fx-font-size: 12px; -fx-font-weight: bold; " +
                "-fx-background-radius: 8; -fx-border-color: #111827; " +
                "-fx-border-radius: 8; -fx-cursor: hand; -fx-padding: 7 10;";
    }

    private String fieldStyle(String borderColor) {
        return "-fx-font-size: 14px; -fx-background-radius: 10; " +
                "-fx-border-radius: 10; -fx-border-color: " + borderColor + "; -fx-padding: 10;";
    }

    private Button buildCategoryButton(String cat, List<FoodReservationMenuDAO.MenuItem> items) {
        Button btn = new Button(cat);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setStyle(categoryIdleStyle());
        btn.setOnAction(e -> {
            foodCategoryContainer.getChildren().forEach(n -> {
                if (n instanceof Button b) b.setStyle(categoryIdleStyle());
            });
            btn.setStyle(categoryActiveStyle());
            loadFoodItemsForCategory(cat, items);
        });
        return btn;
    }

    private void loadFoodItemsForCategory(String categoryName,
                                          List<FoodReservationMenuDAO.MenuItem> items) {
        foodSelectedCategoryLabel.setText(categoryName);
        foodItemsGrid.getChildren().clear();
        for (FoodReservationMenuDAO.MenuItem item : items) {
            foodItemsGrid.getChildren().add(buildFoodItemCard(item));
        }
        if (items.isEmpty()) {
            Label empty = new Label("No items in this category.");
            empty.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12px;");
            foodItemsGrid.getChildren().add(empty);
        }
    }

    private HBox buildFoodItemCard(FoodReservationMenuDAO.MenuItem item) {
        HBox card = new HBox(10);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(9, 12, 9, 12));
        card.setStyle(
                "-fx-background-color: #ffffff; -fx-background-radius: 10; " +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 10;");

        VBox info = new VBox(2);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label nameL = new Label(item.name + " - ₱" + String.format("%,.2f", item.price));
        nameL.setWrapText(true);
        nameL.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        info.getChildren().add(nameL);

        Button addBtn = new Button("+ Add");
        addBtn.setStyle(
                "-fx-background-color: #111827; -fx-text-fill: white; " +
                        "-fx-font-size: 11px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 6; -fx-cursor: hand; -fx-padding: 5 10;");
        addBtn.setOnAction(e -> addFoodToCart(item));

        card.setOnMouseEntered(e -> card.setStyle(
                "-fx-background-color: #f2f2f2; -fx-background-radius: 10; " +
                        "-fx-border-color: #000000; -fx-border-width: 2; " +
                        "-fx-border-radius: 10; " +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.35), 14, 0.20, 0, 0);"));
        card.setOnMouseExited(e -> card.setStyle(
                "-fx-background-color: #ffffff; -fx-background-radius: 10; " +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 10;"));

        card.getChildren().addAll(info, addBtn);
        return card;
    }

    private void addFoodToCart(FoodReservationMenuDAO.MenuItem item) {
        for (FoodCartItem ci : foodCartItems) {
            if (ci.getFoodId() == item.foodId && !ci.hasPackaging()) {
                ci.setQuantity(ci.getQuantity() + 1);
                if (foodCartTable != null) foodCartTable.refresh();
                updateFoodCartTotal();
                return;
            }
        }
        foodCartItems.add(new FoodCartItem(item.foodId, item.name, item.price));
        updateFoodCartTotal();
    }

    // ── Cart table ─────────────────────────────────────────────────────────
    private TableView<FoodCartItem> buildFoodCartTable() {
        TableView<FoodCartItem> table = new TableView<>(foodCartItems);
        table.setMinHeight(210);
        VBox.setVgrow(table, Priority.ALWAYS);
        table.setStyle(
                "-fx-font-size: 12px; -fx-text-fill: black; " +
                        "-fx-control-inner-background: white; " +
                        "-fx-table-cell-border-color: #9ca3af; " +
                        "-fx-border-color: #9ca3af; -fx-border-width: 1;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No items added yet"));

        // Name
        TableColumn<FoodCartItem, String> nameCol = new TableColumn<>("");
        Label itemHeader = new Label("Item");
        itemHeader.setStyle("-fx-text-fill: black; -fx-font-weight: bold;");
        nameCol.setGraphic(itemHeader);
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
        nameCol.setMinWidth(90);
        nameCol.setPrefWidth(110);
        nameCol.setCellFactory(col -> new TableCell<>() {
            private final Label itemLabel = new Label();
            {
                itemLabel.setWrapText(true);
                itemLabel.setStyle("-fx-text-fill: black;");
                itemLabel.maxWidthProperty().bind(widthProperty().subtract(10));
            }

            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    itemLabel.setText(null);
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                itemLabel.setText(value);
                setGraphic(itemLabel);
                setTooltip(new Tooltip(value));
            }
        });

        // Qty with +/- controls
        TableColumn<FoodCartItem, Integer> qtyCol = new TableColumn<>("");
        Label qtyHeader = new Label("Qty");
        qtyHeader.setStyle("-fx-text-fill: black; -fx-font-weight: bold;");
        qtyCol.setGraphic(qtyHeader);
        qtyCol.setCellValueFactory(
                d -> new SimpleIntegerProperty(d.getValue().getQuantity()).asObject());
        qtyCol.setMinWidth(105);
        qtyCol.setPrefWidth(105);
        qtyCol.setMaxWidth(105);
        qtyCol.setResizable(false);
        qtyCol.setCellFactory(col -> new TableCell<>() {
            private final Button minus    = new Button("-");
            private final Label  qtyLabel = new Label();
            private final Button plus     = new Button("+");
            private final HBox   box      = new HBox(3, minus, qtyLabel, plus);
            {
                box.setAlignment(Pos.CENTER);

                String s = "-fx-background-color:#e5e7eb; " +
                        "-fx-text-fill:#000000; " +
                        "-fx-border-color:#9ca3af; -fx-border-width:1; " +
                        "-fx-font-weight:bold; -fx-font-size:14px; " +
                        "-fx-background-radius:4; -fx-border-radius:4; " +
                        "-fx-min-width:24; -fx-pref-width:24; -fx-max-width:24; " +
                        "-fx-min-height:24; -fx-pref-height:24; -fx-max-height:24; " +
                        "-fx-padding:0; -fx-content-display:center; -fx-cursor:hand;";

                minus.setStyle(s);
                plus.setStyle(s);
                minus.setText("-");
                plus.setText("+");
                minus.setAlignment(Pos.CENTER);
                plus.setAlignment(Pos.CENTER);
                minus.setContentDisplay(ContentDisplay.CENTER);
                plus.setContentDisplay(ContentDisplay.CENTER);
                minus.setFocusTraversable(false);
                plus.setFocusTraversable(false);

                qtyLabel.setStyle("-fx-text-fill:#000000; -fx-font-weight:bold; -fx-font-size:13px;");
                qtyLabel.setMinWidth(18);
                qtyLabel.setPrefWidth(18);
                qtyLabel.setAlignment(Pos.CENTER);
                minus.setOnAction(e -> {
                    if (getIndex() < 0 || getIndex() >= getTableView().getItems().size()) return;
                    FoodCartItem ci = getTableView().getItems().get(getIndex());
                    if (ci.getQuantity() > 1) ci.setQuantity(ci.getQuantity() - 1);
                    else foodCartItems.remove(ci);
                    getTableView().refresh();
                    updateFoodCartTotal();
                });
                plus.setOnAction(e -> {
                    if (getIndex() < 0 || getIndex() >= getTableView().getItems().size()) return;
                    FoodCartItem ci = getTableView().getItems().get(getIndex());
                    ci.setQuantity(ci.getQuantity() + 1);
                    getTableView().refresh();
                    updateFoodCartTotal();
                });
            }
            @Override protected void updateItem(Integer qty, boolean empty) {
                super.updateItem(qty, empty);
                if (empty || qty == null) { setGraphic(null); return; }
                qtyLabel.setText(String.valueOf(qty));
                setGraphic(box);
            }
        });

        // Subtotal
        TableColumn<FoodCartItem, Double> subCol = new TableColumn<>("");
        Label subtotalHeader = new Label("Subtotal");
        subtotalHeader.setStyle("-fx-text-fill: black; -fx-font-weight: bold;");
        subCol.setGraphic(subtotalHeader);
        subCol.setCellValueFactory(
                d -> new SimpleDoubleProperty(d.getValue().getSubtotal()).asObject());
        subCol.setMinWidth(72);
        subCol.setPrefWidth(76);
        subCol.setMaxWidth(82);
        subCol.setResizable(false);
        subCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱%.2f", val));
            }
        });

        // Packaging — Void column, NO setCellValueFactory
        TableColumn<FoodCartItem, Void> pkgCol = new TableColumn<>("");
        Label packageHeader = new Label("📦");
        packageHeader.setStyle("-fx-text-fill: black; -fx-font-weight: bold;");
        pkgCol.setGraphic(packageHeader);
        pkgCol.setMinWidth(42);
        pkgCol.setPrefWidth(42);
        pkgCol.setMaxWidth(42);
        pkgCol.setResizable(false);
        pkgCol.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("📦");
            {
                btn.setStyle(
                        "-fx-background-color: transparent; -fx-font-size: 14px; " +
                                "-fx-text-fill: black; -fx-cursor: hand; -fx-padding: 2 4;");
                btn.setTooltip(new Tooltip("Select packaging for this item"));
                btn.setOnAction(e -> {
                    if (getIndex() < 0 || getIndex() >= getTableView().getItems().size()) return;
                    FoodCartItem ci = getTableView().getItems().get(getIndex());
                    openFoodReservationPackagingDialog(ci);
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty) { setGraphic(null); return; }
                FoodCartItem ci = getTableView().getItems().get(getIndex());
                btn.setStyle(ci.hasPackaging()
                        ? "-fx-background-color: #dcfce7; -fx-background-radius: 6; " +
                          "-fx-text-fill: black; -fx-font-size: 13px; -fx-cursor: hand; -fx-padding: 2 4;"
                        : "-fx-background-color: #fee2e2; -fx-background-radius: 6; " +
                          "-fx-text-fill: black; -fx-font-size: 13px; -fx-cursor: hand; -fx-padding: 2 4;");
                setGraphic(btn);
            }
        });

        table.getColumns().addAll(nameCol, qtyCol, subCol, pkgCol);
        return table;
    }

    private void updateFoodCartTotal() {
        double total = foodCartItems.stream().mapToDouble(FoodCartItem::getSubtotal).sum();
        if (foodCartTotalLabel != null)
            foodCartTotalLabel.setText("Total: ₱" + String.format("%,.2f", total));

        selectedPackagePrice = total;
        selectedPackageName  = "Custom Food Order";
        customOrderSummary   = buildOrderSummary();

        if (foodPackageField != null) {
            foodPackageField.setText(total > 0
                    ? "Custom Order (Total: ₱" + String.format("%,.2f", total) + ")"
                    : "");
        }
        if ("Down".equals(foodPaymentfullORdown.getValue())) updateFoodBalanceLabel();
    }

    private String buildOrderSummary() {
        if (foodCartItems.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (FoodCartItem ci : foodCartItems)
            sb.append("• ").append(ci.getName())
                    .append(" x").append(ci.getQuantity()).append("\n");
        return sb.toString().trim();
    }

    // ── Packaging dialog ───────────────────────────────────────────────────
    private void openFoodReservationPackagingDialog(FoodCartItem cartItem) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Packaging — " + cartItem.getName());
        dialog.setResizable(false);

        List<Packaging> allPackaging;
        try {
            allPackaging = new PackagingDAO().getAllPackaging();
        } catch (SQLException e) {
            showAlert(Alert.AlertType.ERROR, "Error", "Failed to load packaging inventory.");
            return;
        }

        Map<Integer, Double> quantities = new HashMap<>();
        for (ReservationPackagingItem sp : cartItem.getSelectedPackaging())
            quantities.put(sp.getId(), sp.getQuantity());

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color: white;");
        root.setPrefWidth(520);

        // Header
        HBox headerBar = new HBox(10);
        headerBar.setAlignment(Pos.CENTER_LEFT);
        headerBar.setStyle("-fx-background-color: #111111; -fx-padding: 14 20;");
        Label headerLbl = new Label("Select Packaging");
        headerLbl.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: white;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label itemLbl = new Label("for: " + cartItem.getName());
        itemLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #aaaaaa;");
        headerBar.getChildren().addAll(headerLbl, spacer, itemLbl);

        // Search
        TextField searchField = new TextField();
        searchField.setPromptText("Search packaging...");
        searchField.setStyle(
                "-fx-background-radius: 8; -fx-border-color: #d1d5db; " +
                        "-fx-border-radius: 8; -fx-padding: 6 10; -fx-font-size: 13px;");
        HBox searchBar = new HBox(searchField);
        searchBar.setPadding(new Insets(10, 16, 10, 16));
        searchBar.setStyle(
                "-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb; " +
                        "-fx-border-width: 0 0 1 0;");
        HBox.setHgrow(searchField, Priority.ALWAYS);

        // Table
        TableView<Packaging> pkgTable = new TableView<>();
        pkgTable.setStyle("-fx-font-size: 12px;");
        pkgTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(pkgTable, Priority.ALWAYS);
        pkgTable.setPlaceholder(new Label("No packaging items found."));

        ObservableList<Packaging> masterList = FXCollections.observableArrayList(allPackaging);
        javafx.collections.transformation.FilteredList<Packaging> filtered =
                new javafx.collections.transformation.FilteredList<>(masterList, p -> true);
        pkgTable.setItems(filtered);

        searchField.textProperty().addListener((obs, ov, nv) -> {
            String kw = nv == null ? "" : nv.trim().toLowerCase();
            filtered.setPredicate(p -> kw.isEmpty()
                    || p.getName().toLowerCase().contains(kw)
                    || p.getUnit().toLowerCase().contains(kw));
        });

        TableColumn<Packaging, String> nameCol2 = new TableColumn<>("Packaging");
        nameCol2.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
        nameCol2.setPrefWidth(180);

        TableColumn<Packaging, Double> stockCol = new TableColumn<>("In Stock");
        stockCol.setCellValueFactory(
                d -> new SimpleDoubleProperty(d.getValue().getQuantity()).asObject());
        stockCol.setPrefWidth(85);
        stockCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); setStyle(""); return; }
                Packaging p = getTableView().getItems().get(getIndex());
                setText(String.format("%.2f", val));
                setStyle(p.isLowStock()
                        ? "-fx-text-fill: #dc2626; -fx-font-weight: bold;" : "");
            }
        });

        TableColumn<Packaging, String> unitCol2 = new TableColumn<>("Unit");
        unitCol2.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUnit()));
        unitCol2.setPrefWidth(65);

        // Qty input column — Void, NO setCellValueFactory
        TableColumn<Packaging, Void> qtyInputCol = new TableColumn<>("Qty to Use");
        qtyInputCol.setPrefWidth(130);
        qtyInputCol.setCellFactory(col -> new TableCell<>() {
            private final Spinner<Double> spinner = new Spinner<>(0.0, 9999.0, 0.0, 1.0);
            private final HBox box = new HBox(spinner);
            {
                spinner.setEditable(true);
                spinner.setPrefWidth(100);
                spinner.getEditor().setStyle("-fx-font-size: 12px;");
                spinner.valueProperty().addListener((obs, oldVal, newVal) -> {
                    if (getIndex() < 0 || getIndex() >= getTableView().getItems().size()) return;
                    Packaging p = getTableView().getItems().get(getIndex());
                    if (newVal != null && newVal > 0) quantities.put(p.getId(), newVal);
                    else quantities.remove(p.getId());
                });
            }
            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setGraphic(null); return; }
                Packaging p = getTableView().getItems().get(getIndex());
                double current = quantities.getOrDefault(p.getId(), 0.0);
                spinner.setValueFactory(
                        new SpinnerValueFactory.DoubleSpinnerValueFactory(0.0, 9999.0, current, 1.0));
                setGraphic(box);
            }
        });

        pkgTable.getColumns().addAll(nameCol2, stockCol, unitCol2, qtyInputCol);

        // Summary bar
        Label summaryLabel = new Label("None selected");
        summaryLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: black;");
        Label summaryTitle = new Label("Selected:");
        summaryTitle.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: black;");
        HBox summaryBar = new HBox(8, summaryTitle, summaryLabel);
        summaryBar.setAlignment(Pos.CENTER_LEFT);
        summaryBar.setStyle(
                "-fx-background-color: #dcfce7; -fx-border-color: #86efac; " +
                        "-fx-border-width: 1 0 1 0; -fx-padding: 8 16;");

        // Footer buttons
        Button clearBtn = new Button("Clear All");
        clearBtn.setStyle(
                "-fx-background-color: #ef4444; -fx-text-fill: white; " +
                        "-fx-font-size: 12px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");

        Button cancelBtn2 = new Button("Cancel");
        cancelBtn2.setStyle(
                "-fx-background-color: #e5e7eb; -fx-text-fill: #374151; " +
                        "-fx-font-size: 12px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");

        Button confirmBtn2 = new Button("✔ Confirm");
        confirmBtn2.setStyle(
                "-fx-background-color: #22c55e; -fx-text-fill: white; " +
                        "-fx-font-size: 12px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");

        final boolean[] confirmed = {false};

        clearBtn.setOnAction(e -> {
            quantities.clear();
            pkgTable.refresh();
            summaryLabel.setText("None selected");
        });
        cancelBtn2.setOnAction(e -> dialog.close());
        confirmBtn2.setOnAction(e -> {
            long count = quantities.values().stream().filter(v -> v > 0).count();
            summaryLabel.setText(count > 0 ? count + " item(s) selected" : "None selected");
            confirmed[0] = true;
            dialog.close();
        });

        HBox footer = new HBox(8, clearBtn, cancelBtn2, confirmBtn2);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.setStyle(
                "-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb; " +
                        "-fx-border-width: 1 0 0 0; -fx-padding: 12 16;");

        root.getChildren().addAll(headerBar, searchBar, pkgTable, summaryBar, footer);
        dialog.setScene(new Scene(root, 520, 540));
        dialog.showAndWait();

        if (confirmed[0]) {
            List<ReservationPackagingItem> result = new ArrayList<>();
            for (Packaging p : allPackaging) {
                Double qty = quantities.get(p.getId());
                if (qty != null && qty > 0)
                    result.add(new ReservationPackagingItem(p, qty));
            }
            cartItem.setSelectedPackaging(result);

            // Merge back if packaging cleared
            if (!cartItem.hasPackaging()) {
                foodCartItems.stream()
                        .filter(ci -> ci != cartItem
                                && ci.getFoodId() == cartItem.getFoodId()
                                && !ci.hasPackaging())
                        .findFirst()
                        .ifPresent(sibling -> {
                            sibling.setQuantity(sibling.getQuantity() + cartItem.getQuantity());
                            foodCartItems.remove(cartItem);
                        });
            }
            if (foodCartTable != null) foodCartTable.refresh();
        }
    }

    // ── Package / menu reference panels ───────────────────────────────────
    private void populatePackagesList() {
        if (packagesListBox == null) return;
        packagesListBox.getChildren().clear();
        List<PackageDAO.Package> livePackages = PackageDAO.getAllPackages();
        if (livePackages.isEmpty()) {
            Label emptyLabel = new Label("No event packages available.");
            emptyLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
            packagesListBox.getChildren().add(emptyLabel);
            return;
        }
        for (PackageDAO.Package pkg : livePackages) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(4, 6, 4, 6));
            row.setStyle("-fx-background-color: #f9fafb; -fx-background-radius: 6; -fx-border-color: #e5e7eb; -fx-border-radius: 6;");

            VBox info = new VBox(1);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label nameLabel = new Label(pkg.packageName);
            nameLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            Label guestLabel = new Label("Up to " + pkg.maxGuests + " guests");
            guestLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #6b7280;");
            info.getChildren().addAll(nameLabel, guestLabel);

            Label priceLabel = new Label("₱" + String.format("%,.2f", pkg.price));
            priceLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #000000;");
            priceLabel.setMinWidth(Region.USE_PREF_SIZE);
            row.getChildren().addAll(info, priceLabel);
            packagesListBox.getChildren().add(row);
        }
    }

    private void populateFoodMenuList() {
        if (foodMenuListBox == null) return;
        foodMenuListBox.getChildren().clear();
        Map<String, List<FoodReservationMenuDAO.MenuItem>> menuByCategory =
                foodMenuDAO.getMenuByCategory();
        if (menuByCategory.isEmpty()) {
            Label empty = new Label("No menu items found.");
            empty.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af;");
            foodMenuListBox.getChildren().add(empty);
            return;
        }
        for (Map.Entry<String, List<FoodReservationMenuDAO.MenuItem>> entry : menuByCategory.entrySet()) {
            VBox categoryCard = new VBox(6);
            categoryCard.setPadding(new Insets(9, 10, 9, 10));
            categoryCard.setStyle("-fx-background-color: #f9fafb; -fx-background-radius: 8; " +
                    "-fx-border-color: #e5e7eb; -fx-border-radius: 8;");

            Label sectionLabel = new Label("▸ " + entry.getKey());
            sectionLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            categoryCard.getChildren().add(sectionLabel);

            for (FoodReservationMenuDAO.MenuItem item : entry.getValue()) {
                Label itemLabel = new Label(item.name + " - ₱" + String.format("%,.2f", item.price));
                itemLabel.setWrapText(true);
                itemLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #111827; -fx-padding: 2 0 2 12;");
                categoryCard.getChildren().add(itemLabel);
            }
            foodMenuListBox.getChildren().add(categoryCard);
        }
    }

    // ── Date picker ────────────────────────────────────────────────────────
    private void setupDatePicker(DatePicker dp) {
        if (dp == null) return;

        // Keep all DatePicker/calendar colors in the requested black, white, and gray palette.
        java.net.URL themeCss = getClass().getResource("ReservationThemeFix.css");
        if (themeCss != null && !dp.getStylesheets().contains(themeCss.toExternalForm())) {
            dp.getStylesheets().add(themeCss.toExternalForm());
        }

        dp.setDayCellFactory(picker -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (empty || date == null) {
                    setStyle("");
                    return;
                }
                setStyle("");
                if (date.isBefore(LocalDate.now())) {
                    setDisable(true);
                    setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #000000;");
                }
            }
        });
    }

    @FXML private void handleOpenClock()     { openClockPopup(eventTimeField); }
    @FXML private void handleOpenFoodClock() { openClockPopup(foodTimeField); }

    private void openClockPopup(TextField targetField) {
        Stage clockStage = new Stage();
        clockStage.initModality(Modality.APPLICATION_MODAL);
        clockStage.initStyle(StageStyle.UNDECORATED);

        SpinnerValueFactory.IntegerSpinnerValueFactory hourFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 12, 7);
        hourFactory.setWrapAround(true);
        Spinner<Integer> hourSpinner = new Spinner<>(hourFactory);

        SpinnerValueFactory.IntegerSpinnerValueFactory minuteFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 59, 0, 5);
        minuteFactory.setWrapAround(true);
        Spinner<Integer> minuteSpinner = new Spinner<>(minuteFactory);

        hourSpinner.setPrefWidth(80);  hourSpinner.setPrefHeight(44);
        hourSpinner.setStyle("-fx-font-size: 16px;"); hourSpinner.setEditable(true);
        minuteSpinner.setPrefWidth(80); minuteSpinner.setPrefHeight(44);
        minuteSpinner.setStyle("-fx-font-size: 16px;"); minuteSpinner.setEditable(true);

        ToggleGroup amPmGroup = new ToggleGroup();
        ToggleButton amBtn    = new ToggleButton("AM");
        ToggleButton pmBtn    = new ToggleButton("PM");
        amBtn.setToggleGroup(amPmGroup); pmBtn.setToggleGroup(amPmGroup);
        amBtn.setSelected(true);
        amBtn.setPrefWidth(60); amBtn.setPrefHeight(44);
        pmBtn.setPrefWidth(60); pmBtn.setPrefHeight(44);
        String toggleBase = "-fx-font-size: 14px; -fx-background-radius: 8; -fx-cursor: hand;";
        amBtn.setStyle(toggleBase); pmBtn.setStyle(toggleBase);

        HBox amPmBox     = new HBox(4, amBtn, pmBtn);
        amPmBox.setAlignment(Pos.CENTER);
        Label colonLabel = new Label(":");
        colonLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");
        HBox spinnerRow  = new HBox(8, hourSpinner, colonLabel, minuteSpinner, amPmBox);
        spinnerRow.setAlignment(Pos.CENTER);

        Button confirmBtn = new Button("✔ Set Time");
        confirmBtn.setPrefWidth(180); confirmBtn.setPrefHeight(44);
        confirmBtn.setStyle(
                "-fx-background-color: #000000; -fx-text-fill: white;" +
                        "-fx-font-size: 14px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;");
        confirmBtn.setOnAction(e -> {
            int h    = hourSpinner.getValue();
            int m    = minuteSpinner.getValue();
            String p = amBtn.isSelected() ? "AM" : "PM";
            targetField.setText(h + ":" + String.format("%02d", m) + " " + p);
            clockStage.close();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefWidth(100); cancelBtn.setPrefHeight(44);
        cancelBtn.setStyle(
                "-fx-background-color: #FF0000; -fx-text-fill: #FFFFFF;" +
                        "-fx-font-size: 14px; -fx-background-radius: 10; -fx-cursor: hand;");
        cancelBtn.setOnAction(e -> clockStage.close());

        HBox buttonRow  = new HBox(8, confirmBtn, cancelBtn);
        buttonRow.setAlignment(Pos.CENTER);
        Label titleLabel = new Label("🕐  Select Time");
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");

        VBox layout = new VBox(20, titleLabel, new Separator(), spinnerRow, buttonRow);
        layout.setAlignment(Pos.CENTER);
        layout.setStyle(
                "-fx-background-color: #616161; -fx-padding: 30;" +
                        "-fx-background-radius: 14; -fx-border-radius: 14; -fx-border-color: #616161;");
        Scene scene = new Scene(layout, 440, 220);
        scene.setFill(null);
        clockStage.setScene(scene);
        clockStage.showAndWait();
    }

    private String paymentComboBaseStyle() {
        return "-fx-font-size: 14px; -fx-background-radius: 10; " +
                "-fx-border-radius: 10; -fx-border-color: #e5e7eb; " +
                "-fx-background-color: #ffffff; -fx-text-fill: #111827;";
    }

    private String paymentTextColor(String value) {
        return ("GCash".equalsIgnoreCase(value) || "Down".equalsIgnoreCase(value) || "Downpayment".equalsIgnoreCase(value))
                ? "white" : "black";
    }

    private void stylePaymentCombo(ComboBox<String> combo, String value) {
        if (combo == null) return;
        if ("GCash".equalsIgnoreCase(value)) {
            combo.setStyle("-fx-font-size: 14px; -fx-background-radius: 10; -fx-border-radius: 10; " +
                    "-fx-border-color: #0ea5e9; -fx-background-color: #0ea5e9; -fx-text-fill: white;");
        } else if ("Cash".equalsIgnoreCase(value) || "Full".equalsIgnoreCase(value)) {
            combo.setStyle("-fx-font-size: 14px; -fx-background-radius: 10; -fx-border-radius: 10; " +
                    "-fx-border-color: #22c55e; -fx-background-color: #dcfce7; -fx-text-fill: black;");
        } else if ("Down".equalsIgnoreCase(value) || "Downpayment".equalsIgnoreCase(value)) {
            combo.setStyle("-fx-font-size: 14px; -fx-background-radius: 10; -fx-border-radius: 10; " +
                    "-fx-border-color: #111827; -fx-background-color: #111827; -fx-text-fill: white;");
        } else {
            combo.setStyle(paymentComboBaseStyle());
        }

        combo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item);
                setStyle("-fx-text-fill: " + paymentTextColor(item) + "; -fx-font-size: 14px;");
            }
        });
        combo.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item);
                setStyle("-fx-text-fill: #111827; -fx-font-size: 14px;");
            }
        });
    }

    // ── Payment handlers ───────────────────────────────────────────────────
    @FXML
    private void handlePaymentTypeChanged() {
        String selected = eventPaymentfullORdown.getValue();
        stylePaymentCombo(eventPaymentfullORdown, selected);
        stylePaymentCombo(eventPaymentComboBox, eventPaymentComboBox.getValue());
        boolean isDown  = "Down".equals(selected);
        eventAmountPaidField.setVisible(isDown); eventAmountPaidField.setManaged(isDown);
        eventBalanceLabel.setVisible(isDown);    eventBalanceLabel.setManaged(isDown);
        if (isDown) {
            if (eventAmountPaidField.getUserData() == null) {
                eventAmountPaidField.setUserData("listenerAttached");
                eventAmountPaidField.textProperty().addListener((obs, ov, nv) -> updateBalanceLabel());
            }
            updateBalanceLabel();
        } else {
            eventAmountPaidField.clear();
            eventBalanceLabel.setText("");
        }
    }

    private void updateBalanceLabel() {
        try {
            double paid    = Double.parseDouble(eventAmountPaidField.getText().trim());
            double balance = selectedPackagePrice - paid;
            if (balance < 0) {
                eventBalanceLabel.setText("⚠ Amount paid exceeds package price!");
                eventBalanceLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");
            } else {
                eventBalanceLabel.setText("Balance: ₱" + String.format("%,.2f", balance));
                eventBalanceLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #d97706; -fx-font-weight: bold;");
            }
        } catch (NumberFormatException e) {
            eventBalanceLabel.setText("Enter a valid amount");
            eventBalanceLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #9ca3af; -fx-font-weight: bold;");
        }
    }

    @FXML
    private void handleFoodPaymentTypeChanged() {
        String selected = foodPaymentfullORdown.getValue();
        stylePaymentCombo(foodPaymentfullORdown, selected);
        stylePaymentCombo(foodPaymentComboBox, foodPaymentComboBox.getValue());
        boolean isDown  = "Down".equals(selected);
        foodAmountPaidField.setVisible(isDown); foodAmountPaidField.setManaged(isDown);
        foodBalanceLabel.setVisible(isDown);    foodBalanceLabel.setManaged(isDown);
        if (isDown) {
            if (foodAmountPaidField.getUserData() == null) {
                foodAmountPaidField.setUserData("listenerAttached");
                foodAmountPaidField.textProperty().addListener((obs, ov, nv) -> updateFoodBalanceLabel());
            }
            updateFoodBalanceLabel();
        } else {
            foodAmountPaidField.clear();
            foodBalanceLabel.setText("");
        }
    }

    private void updateFoodBalanceLabel() {
        try {
            double paid    = Double.parseDouble(foodAmountPaidField.getText().trim());
            double balance = selectedPackagePrice - paid;
            if (balance < 0) {
                foodBalanceLabel.setText("⚠ Amount paid exceeds order total!");
                foodBalanceLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");
            } else {
                foodBalanceLabel.setText("Balance: ₱" + String.format("%,.2f", balance));
                foodBalanceLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #d97706; -fx-font-weight: bold;");
            }
        } catch (NumberFormatException e) {
            foodBalanceLabel.setText("Enter a valid amount");
            foodBalanceLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #9ca3af; -fx-font-weight: bold;");
        }
    }

    // ── Package chooser ────────────────────────────────────────────────────
    @FXML
    private void handleChoosePackage() {
        Stage pkgStage = new Stage();
        pkgStage.initModality(Modality.APPLICATION_MODAL);
        pkgStage.setTitle("Choose a Package");
        setStageIcon(pkgStage, "Packaging.png");

        VBox mainLayout = new VBox(16);
        mainLayout.setStyle("-fx-padding: 24; -fx-background-color: #616161;");
        Label title = new Label("Select a Package");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");
        Label subtitle = new Label("Choose the package that best fits your event needs.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: #FFFFFF;");
        mainLayout.getChildren().addAll(title, subtitle);

        List<PackageDAO.Package> livePackages = PackageDAO.getAllPackages();
        if (livePackages.isEmpty()) {
            Label empty = new Label("No packages available. Please add packages first.");
            empty.setStyle("-fx-font-size: 13px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
            mainLayout.getChildren().add(empty);
        }

        for (PackageDAO.Package pkg : livePackages) {
            VBox card = new VBox(8);
            card.setStyle(
                    "-fx-background-color: #ffffff; -fx-border-color: #000000; " +
                            "-fx-border-width: 1; -fx-padding: 16; " +
                            "-fx-border-radius: 12; -fx-background-radius: 12;");
            card.setOnMouseEntered(e -> card.setStyle(
                    "-fx-background-color: #DADADA; -fx-border-color: #000000; " +
                            "-fx-border-width: 2; -fx-padding: 16; " +
                            "-fx-border-radius: 12; -fx-background-radius: 12;"));
            card.setOnMouseExited(e -> card.setStyle(
                    "-fx-background-color: #ffffff; -fx-border-color: #000000; " +
                            "-fx-border-width: 1; -fx-padding: 16; " +
                            "-fx-border-radius: 12; -fx-background-radius: 12;"));

            HBox headerRow = new HBox();
            headerRow.setAlignment(Pos.CENTER_LEFT);
            Label pkgName  = new Label(pkg.packageName);
            pkgName.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #000000;");
            Label pkgPrice = new Label("₱" + String.format("%,.2f", pkg.price));
            pkgPrice.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #000000;");
            HBox.setHgrow(pkgName, Priority.ALWAYS);
            headerRow.getChildren().addAll(pkgName, pkgPrice);

            String dishesCountStr = pkg.dishCount == null ? "—" : String.valueOf(pkg.dishCount);
            Label dishesInfo = new Label("🍽  " + dishesCountStr + " dishes   👥 Up to " + pkg.maxGuests + " guests");
            dishesInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");

            Label inclusions = new Label(pkg.description == null ? "No details provided." : pkg.description);
            inclusions.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151;");
            inclusions.setWrapText(true);

            Button selectBtn = new Button("Select this Package →");
            selectBtn.setStyle(
                    "-fx-background-color: #000000 ; -fx-text-fill: white; " +
                            "-fx-font-size: 13px; -fx-font-weight: bold; " +
                            "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");
            selectBtn.setOnAction(e -> {
                selectedPackageNumber    = pkg.id;
                selectedPackageName      = pkg.packageName;
                selectedPackagePrice     = pkg.price;
                selectedPackageMaxGuests = pkg.maxGuests;
                eventGuestsField.setText(String.valueOf(pkg.maxGuests));
                eventGuestsField.setStyle(fieldStyle("#e5e7eb"));
                eventPackageField.setText(pkg.packageName + " — ₱" +
                        String.format("%,.2f", selectedPackagePrice) +
                        " (Up to " + pkg.maxGuests + " guests)");
                eventPaymentComboBox.setVisible(true);
                eventPaymentComboBox.setManaged(true);
                eventPaymentfullORdown.setVisible(true);
                eventPaymentfullORdown.setManaged(true);
                if ("Down".equals(eventPaymentfullORdown.getValue())) updateBalanceLabel();
                pkgStage.close();
                javafx.application.Platform.runLater(() -> openDishPickerForPackage(pkg));
            });
            card.getChildren().addAll(headerRow, dishesInfo, inclusions, selectBtn);
            mainLayout.getChildren().add(card);
        }

        mainLayout.getChildren().add(new Separator());

        // Custom package card
        VBox customCard = new VBox(8);
        customCard.setStyle(
                "-fx-background-color: #1f2937; -fx-border-color: #374151; " +
                        "-fx-border-width: 2; -fx-padding: 16; " +
                        "-fx-border-radius: 12; -fx-background-radius: 12;");
        Label customTitle = new Label("✨  Custom Package");
        customTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        Label customSubtitle = new Label("For groups exceeding 250 guests or special requirements");
        customSubtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af;");
        customSubtitle.setWrapText(true);
        Button customBtn = new Button("Create Custom Package →");
        customBtn.setStyle(
                "-fx-background-color: #f59e0b; -fx-text-fill: white; " +
                        "-fx-font-size: 13px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");
        customBtn.setOnAction(e -> { pkgStage.close(); handleCreateCustomPackage(); });
        customCard.getChildren().addAll(customTitle, customSubtitle, customBtn);
        mainLayout.getChildren().add(customCard);

        ScrollPane scroll = new ScrollPane(mainLayout);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        pkgStage.setScene(new Scene(scroll, 520, 640));
        pkgStage.showAndWait();
    }

    private void handleCreateCustomPackage() {
        Stage customStage = new Stage();
        customStage.initModality(Modality.APPLICATION_MODAL);
        customStage.setTitle("Create Custom Package");
        customStage.setResizable(false);
        setStageIcon(customStage, "Packaging.png");

        Label title    = new Label("✨ Custom Package");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        Label subtitle = new Label("For large groups or special requirements exceeding standard packages.");
        subtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #ffffff;");
        subtitle.setWrapText(true);

        Label nameLabel = new Label("Package Name *");
        nameLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        TextField nameField = new TextField();
        nameField.setPromptText("e.g. VIP Package, Corporate Event...");
        nameField.setPrefHeight(40);
        nameField.setStyle("-fx-font-size: 13px; -fx-background-radius: 8; -fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");

        Label guestsLabel = new Label("Expected Number of Guests");
        guestsLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        TextField guestsField = new TextField();
        guestsField.setPromptText("e.g. 300");
        guestsField.setPrefHeight(40);
        guestsField.setStyle("-fx-font-size: 13px; -fx-background-radius: 8; -fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");
        guestsField.textProperty().addListener((obs, ov, nv) -> {
            if (!nv.matches("[0-9]*")) guestsField.setText(ov);
        });

        Label detailsLabel = new Label("Package Details / Inclusions");
        detailsLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        TextArea detailsArea = new TextArea();
        detailsArea.setPromptText("Describe what's included in this custom package...");
        detailsArea.setPrefHeight(120);
        detailsArea.setWrapText(true);
        detailsArea.setStyle("-fx-font-size: 13px; -fx-background-radius: 8; -fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");

        Button confirmBtn = new Button("✔ Use This Package");
        confirmBtn.setPrefHeight(40);
        confirmBtn.setStyle(
                "-fx-background-color: #000000; -fx-text-fill: white; " +
                        "-fx-font-size: 13px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-padding: 8 20; -fx-cursor: hand;");
        confirmBtn.setOnAction(e -> {
            String pkgName = nameField.getText().trim();
            String guests  = guestsField.getText().trim();
            String details = detailsArea.getText().trim();
            if (pkgName.isEmpty()) {
                showAlert(Alert.AlertType.ERROR, "Missing Field", "Please enter a package name.");
                return;
            }
            selectedPackageNumber    = 99;
            selectedPackageName      = pkgName;
            selectedPackagePrice     = 0;
            selectedPackageMaxGuests = guests.isEmpty() ? 9999 : Integer.parseInt(guests);
            if (!guests.isEmpty()) eventGuestsField.setText(guests);
            eventPackageField.setText("✨ " + pkgName +
                    (guests.isEmpty()  ? "" : " (" + guests + " guests)") +
                    (details.isEmpty() ? "" : " — " + details));
            eventPaymentComboBox.setVisible(true);
            eventPaymentComboBox.setManaged(true);
            eventPaymentfullORdown.setVisible(true);
            eventPaymentfullORdown.setManaged(true);
            customStage.close();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefHeight(40);
        cancelBtn.setStyle(
                "-fx-background-color: #f8b4b4; -fx-text-fill: #000000; " +
                        "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 20; -fx-cursor: hand;");
        cancelBtn.setOnAction(e -> customStage.close());

        HBox btnRow = new HBox(10, confirmBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        Separator customSeparator = new Separator();
        customSeparator.setStyle("-fx-background-color: #ffffff;");
        VBox layout = new VBox(12, title, subtitle, customSeparator,
                nameLabel, nameField, guestsLabel, guestsField,
                detailsLabel, detailsArea, btnRow);
        layout.setStyle("-fx-padding: 28; -fx-background-color: #616161;");
        customStage.setScene(new Scene(layout, 480, 500));
        customStage.showAndWait();
    }

    // ── Add reservation routing ────────────────────────────────────────────
    @FXML
    private void handleAddReservation() {
        String type = typeComboBox.getValue();
        if (type == null || type.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please select a reservation type.");
            return;
        }
        if ("Event".equals(type)) handleAddEventReservation();
        else handleAddFoodReservation();
    }

    private void handleAddEventReservation() {
        String name          = eventNameField.getText().trim();
        String contact       = eventContactField.getText().trim();
        LocalDate date       = eventDatePicker.getValue();
        String time          = eventTimeField.getText().trim();
        String guestsText    = eventGuestsField.getText().trim();
        String address       = eventAddressField.getText().trim();
        String paymentMethod = eventPaymentComboBox.getValue();
        String paymentType   = eventPaymentfullORdown.getValue();
        String notes         = eventNotesField.getText().trim();

        if (name.isEmpty() || contact.isEmpty() || date == null || time.isEmpty() || address.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing Fields", "Please fill all required fields!");
            return;
        }
        if (date.isBefore(LocalDate.now())) {
            showAlert(Alert.AlertType.ERROR, "Invalid Date", "Date cannot be in the past!");
            return;
        }
        if (!TIME_PATTERN.matcher(time).matches()) {
            showAlert(Alert.AlertType.ERROR, "Invalid Time", "Time must be in h:mm AM/PM format (e.g. 7:00 AM).");
            return;
        }
        if (!contact.matches("^09\\d{9}$")) {
            showAlert(Alert.AlertType.ERROR, "Invalid Contact",
                    "Contact number must be 11 digits and start with 09\n(e.g. 09123456789).");
            return;
        }
        if (selectedPackageNumber == 0) {
            showAlert(Alert.AlertType.ERROR, "No Package", "Please choose a package first.");
            return;
        }
        if (paymentMethod == null || paymentMethod.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing Field", "Please select a payment method.");
            return;
        }
        if (paymentType == null || paymentType.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing Field", "Please select Full or Down payment.");
            return;
        }

        int totalGuests = 0;
        if (!guestsText.isEmpty()) {
            try {
                totalGuests = Integer.parseInt(guestsText);
                if (totalGuests < 0) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Guests", "Total Guests cannot be negative.");
                    return;
                }
                if (selectedPackageMaxGuests > 0
                        && totalGuests > selectedPackageMaxGuests
                        && selectedPackageNumber != 99) {
                    Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
                    confirmAlert.setTitle("Guest Count Warning");
                    confirmAlert.setHeaderText("⚠ Guest limit exceeded");
                    confirmAlert.setContentText(
                            "You have " + totalGuests + " guests but " +
                                    selectedPackageName + " accommodates up to " +
                                    selectedPackageMaxGuests + " guests.\n\n" +
                                    "Consider upgrading to a larger or Custom Package.\n\n" +
                                    "Do you still want to proceed?");
                    if (confirmAlert.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
                }
            } catch (NumberFormatException e) {
                showAlert(Alert.AlertType.ERROR, "Invalid Guests", "Total Guests must be a number.");
                return;
            }
        }

        double amountPaid = 0, balance = 0;
        if ("Down".equals(paymentType)) {
            String amountText = eventAmountPaidField.getText().trim();
            if (amountText.isEmpty()) {
                showAlert(Alert.AlertType.ERROR, "Missing Field", "Please enter the amount paid.");
                return;
            }
            try {
                amountPaid = Double.parseDouble(amountText);
                if (amountPaid <= 0) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid must be greater than zero.");
                    return;
                }
                if (amountPaid > selectedPackagePrice && selectedPackagePrice > 0) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid cannot exceed the package price.");
                    return;
                }
                balance = selectedPackagePrice - amountPaid;
            } catch (NumberFormatException e) {
                showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Please enter a valid number for amount paid.");
                return;
            }
        } else {
            amountPaid = selectedPackagePrice;
            balance    = 0;
        }

        String normalizedTime = time.toUpperCase()
                .replaceAll("(?i)(AM|PM)", " $1")
                .replaceAll("\\s+", " ").trim();
        String dateTime = date.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + normalizedTime;

        int reservationId = reservationDAO.addReservation(
                name, contact, "Event", dateTime, selectedPackageNumber,
                totalGuests, address, paymentMethod, notes,
                selectedPackageName, selectedPackagePrice, selectedPackageDishesSummary,
                paymentType, amountPaid, balance);

        if (reservationId > 0) {
            lastEventReservationId = reservationId;
            lastEventInvoiceNumber = ReservationDAO.getInvoiceNumber(reservationId);

            // Snapshot BEFORE handleClear() wipes the form below — this is
            // what lets Print Receipt / Sales Invoice reprint the ACTUAL
            // saved reservation afterward, same pattern as OrderController.
            lastEventName           = name;
            lastEventContact        = contact;
            lastEventAddress        = address;
            lastEventTime           = time;
            lastEventPackageName    = selectedPackageName;
            lastEventPrice          = selectedPackagePrice;
            lastEventPaymentMethod  = paymentMethod;
            lastEventPaymentType    = paymentType;
            lastEventAmountPaid     = amountPaid;
            lastEventBalance        = balance;
            lastEventNotes          = notes;
            lastEventDishesSummary  = selectedPackageDishesSummary;
            lastEventDateTime       = LocalDateTime.now();

            String successMsg = "✅ Event reservation added successfully!\n\n" +
                    "Reservation ID: " + reservationId +
                    (lastEventInvoiceNumber != null ? "\nInvoice #: " + lastEventInvoiceNumber : "") +
                    "\n\nWould you like to print the receipt or invoice now?";

            Alert success = new Alert(Alert.AlertType.CONFIRMATION);
            success.setTitle("Success");
            success.setHeaderText("Reservation Confirmed!");
            success.setContentText(successMsg);

            ButtonType printReceiptBtn = new ButtonType("Print Receipt");
            ButtonType printInvoiceBtn = new ButtonType("Print Invoice");
            ButtonType closeOnlyBtn    = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
            success.getButtonTypes().setAll(printReceiptBtn, printInvoiceBtn, closeOnlyBtn);

            loadDashboardStats();
            handleClear();

            success.showAndWait().ifPresent(btn -> {
                if (btn == printReceiptBtn) printLastEventReceipt();
                else if (btn == printInvoiceBtn) printLastEventInvoice();
            });
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to save the reservation. Please try again.");
        }
    }

    private void handleAddFoodReservation() {
        String name          = foodNameField.getText().trim();
        String contact       = foodContactField.getText().trim();
        LocalDate date       = foodDatePicker.getValue();
        String time          = foodTimeField.getText().trim();
        String address       = foodAddressField.getText().trim();
        String paymentMethod = foodPaymentComboBox.getValue();
        String notes         = foodNotesField.getText().trim();

        if (name.isEmpty() || contact.isEmpty() || date == null || time.isEmpty() || address.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing Fields", "Please fill all required fields!");
            return;
        }
        if (date.isBefore(LocalDate.now())) {
            showAlert(Alert.AlertType.ERROR, "Invalid Date", "Date cannot be in the past!");
            return;
        }
        if (!TIME_PATTERN.matcher(time).matches()) {
            showAlert(Alert.AlertType.ERROR, "Invalid Time", "Time must be in h:mm AM/PM format (e.g. 7:00 AM).");
            return;
        }
        if (!contact.matches("^09\\d{9}$")) {
            showAlert(Alert.AlertType.ERROR, "Invalid Contact",
                    "Contact number must be 11 digits and start with 09\n(e.g. 09123456789).");
            return;
        }
        if (foodCartItems.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "No Order", "Please add at least one food item to your order.");
            return;
        }

        List<String> unpackaged = new ArrayList<>();
        for (FoodCartItem ci : foodCartItems) {
            if (!ci.hasPackaging()) unpackaged.add(ci.getName());
        }
        if (!unpackaged.isEmpty()) {
            StringBuilder msg = new StringBuilder("The following items need packaging assigned:\n\n");
            unpackaged.forEach(n -> msg.append("  • ").append(n).append("\n"));
            msg.append("\nClick the 📦 button on each cart row to assign packaging.");
            Alert a = new Alert(Alert.AlertType.WARNING);
            a.setTitle("Packaging Required");
            a.setHeaderText("📦 All items must have packaging selected!");
            a.setContentText(msg.toString());
            a.showAndWait();
            return;
        }

        if (paymentMethod == null || paymentMethod.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing Field", "Please select a payment method.");
            return;
        }
        String paymentType = foodPaymentfullORdown.getValue();
        if (paymentType == null || paymentType.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing Field", "Please select Full or Down payment.");
            return;
        }

        double totalPrice = foodCartItems.stream().mapToDouble(FoodCartItem::getSubtotal).sum();
        double amountPaid = 0, balance = 0;

        if ("Down".equals(paymentType)) {
            String amountText = foodAmountPaidField.getText().trim();
            if (amountText.isEmpty()) {
                showAlert(Alert.AlertType.ERROR, "Missing Field", "Please enter the amount paid.");
                return;
            }
            try {
                amountPaid = Double.parseDouble(amountText);
                if (amountPaid <= 0) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid must be greater than zero.");
                    return;
                }
                if (amountPaid > totalPrice) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid cannot exceed the order total.");
                    return;
                }
                balance = totalPrice - amountPaid;
            } catch (NumberFormatException e) {
                showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Please enter a valid number for amount paid.");
                return;
            }
        } else {
            amountPaid = totalPrice;
            balance    = 0;
        }

        String normalizedTime = time.toUpperCase()
                .replaceAll("(?i)(AM|PM)", " $1")
                .replaceAll("\\s+", " ").trim();
        String dateTime = date.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + normalizedTime;

        StringBuilder summaryBuilder = new StringBuilder();
        List<ReservationDAO.FoodItem> itemsToSave = new ArrayList<>();
        for (FoodCartItem ci : foodCartItems) {
            summaryBuilder.append("• ").append(ci.getName()).append(" x").append(ci.getQuantity()).append("\n");
            itemsToSave.add(new ReservationDAO.FoodItem(
                    ci.getFoodId(), ci.getName(), ci.getPrice(), ci.getQuantity()));
        }
        String orderSummary = summaryBuilder.toString().trim();

        int reservationId = reservationDAO.addReservation(
                name, contact, "Food", dateTime, 0,
                0, address, paymentMethod, notes,
                "Custom Food Order", totalPrice, orderSummary,
                paymentType, amountPaid, balance);

        if (reservationId > 0) {
            if (!itemsToSave.isEmpty())
                reservationDAO.saveReservationFoodItems(reservationId, itemsToSave);
            savePackagingSelections(reservationId);

            lastFoodReservationId = reservationId;
            lastFoodInvoiceNumber = ReservationDAO.getInvoiceNumber(reservationId);

            // Snapshot BEFORE handleClear() wipes foodCartItems below.
            lastFoodName          = name;
            lastFoodContact       = contact;
            lastFoodAddress       = address;
            lastFoodTime          = time;
            lastFoodPaymentMethod = paymentMethod;
            lastFoodPaymentType   = paymentType;
            lastFoodAmountPaid    = amountPaid;
            lastFoodBalance       = balance;
            lastFoodTotal         = totalPrice;
            lastFoodNotes         = notes;
            lastFoodItems.clear();
            lastFoodItems.addAll(foodCartItems);
            lastFoodDateTime      = LocalDateTime.now();

            String successMsg = "✅ Food reservation added successfully!\n\n" +
                    "Reservation ID: " + reservationId +
                    (lastFoodInvoiceNumber != null ? "\nInvoice #: " + lastFoodInvoiceNumber : "") +
                    "\n\nWould you like to print the receipt or invoice now?";

            Alert success = new Alert(Alert.AlertType.CONFIRMATION);
            success.setTitle("Success");
            success.setHeaderText("Reservation Confirmed!");
            success.setContentText(successMsg);

            ButtonType printReceiptBtn = new ButtonType("Print Receipt");
            ButtonType printInvoiceBtn = new ButtonType("Print Invoice");
            ButtonType closeOnlyBtn    = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
            success.getButtonTypes().setAll(printReceiptBtn, printInvoiceBtn, closeOnlyBtn);

            loadDashboardStats();
            handleClear();

            success.showAndWait().ifPresent(btn -> {
                if (btn == printReceiptBtn) printLastFoodReceipt();
                else if (btn == printInvoiceBtn) printLastFoodInvoice();
            });
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to save the reservation. Please try again.");
        }
    }

    // ── Print Receipt / Sales Invoice — EVENT reservations ──────────────────

    private boolean hasCurrentEventDraft() {
        boolean hasPackage = selectedPackageNumber > 0
                || (selectedPackageName != null && !selectedPackageName.isBlank())
                || (eventPackageField != null && !eventPackageField.getText().trim().isEmpty());
        boolean hasName = eventNameField != null && !eventNameField.getText().trim().isEmpty();
        return hasPackage || hasName;
    }

    @FXML
    private void handlePrintEventReceipt() {
        if (hasCurrentEventDraft()) {
            printEventReceiptFromCurrentForm();
        } else if (lastEventReservationId > 0) {
            printLastEventReceipt();
        } else {
            showWarningAlert("Please select a package and enter customer details before printing.");
        }
    }

    @FXML
    private void handleGenerateEventInvoice() {
        if (hasCurrentEventDraft()) {
            printEventInvoiceFromCurrentForm();
        } else if (lastEventReservationId > 0) {
            printLastEventInvoice();
        } else {
            showWarningAlert("Please select a package and enter customer details before generating the invoice.");
        }
    }

    /** Builds a receipt PREVIEW from whatever is currently entered in the Event form (not yet saved). */
    private void printEventReceiptFromCurrentForm() {
        DocumentContext ctx = buildCurrentEventPreviewContext("printing");
        if (ctx == null) return;
        VBox receiptNode = DocumentPrinter.buildReceiptNode(ctx);
        DocumentPrinter.showPrintableDocument(receiptNode, "Receipt Preview (Unsaved Reservation)",
                DocumentPrinter.RECEIPT_WIDTH, DocumentPrinter.PrintPaperType.THERMAL_80MM_RECEIPT);
    }

    /** Builds a sales-invoice PREVIEW from whatever is currently entered in the Event form (not yet saved). */
    private void printEventInvoiceFromCurrentForm() {
        DocumentContext ctx = buildCurrentEventPreviewContext("generating the invoice");
        if (ctx == null) return;
        VBox invoiceNode = DocumentPrinter.buildSalesInvoiceNode(ctx);
        DocumentPrinter.showPrintableDocument(invoiceNode, "Sales Invoice Preview (Unsaved Reservation)",
                DocumentPrinter.INVOICE_WIDTH, DocumentPrinter.PrintPaperType.A4_SHEET);
    }

    private DocumentContext buildCurrentEventPreviewContext(String actionLabel) {
        String name = eventNameField != null ? eventNameField.getText().trim() : "";
        if (name.isEmpty()) {
            showWarningAlert("Please enter the customer name before " + actionLabel + ".");
            return null;
        }
        String pkgName = (selectedPackageName != null && !selectedPackageName.isBlank())
                ? selectedPackageName
                : (eventPackageField != null ? eventPackageField.getText().trim() : "");
        if (pkgName.isEmpty()) {
            showWarningAlert("Please select a package before " + actionLabel + ".");
            return null;
        }

        String contact       = eventContactField != null ? eventContactField.getText().trim() : "";
        String address       = eventAddressField != null ? eventAddressField.getText().trim() : "";
        String time          = eventTimeField != null ? eventTimeField.getText().trim() : "";
        String paymentMethod = (eventPaymentComboBox == null || eventPaymentComboBox.getValue() == null)
                ? "Cash" : eventPaymentComboBox.getValue();
        String paymentType   = (eventPaymentfullORdown != null && "Down".equals(eventPaymentfullORdown.getValue()))
                ? "Down" : "Full";
        double price         = Math.max(0.0, selectedPackagePrice);
        double enteredPaid   = readDoubleOrZero(eventAmountPaidField);
        double amountPaid    = "Down".equals(paymentType) ? enteredPaid : price;
        double balance       = "Down".equals(paymentType) ? Math.max(0.0, price - amountPaid) : 0.0;
        String notes         = eventNotesField != null ? eventNotesField.getText().trim() : "";
        LocalDateTime dt     = (eventDatePicker != null && eventDatePicker.getValue() != null)
                ? eventDatePicker.getValue().atTime(LocalDateTime.now().toLocalTime())
                : LocalDateTime.now();

        return buildEventContext(
                "PREVIEW", "PREVIEW",
                name, contact, address, time,
                pkgName, price, paymentMethod, paymentType,
                amountPaid, balance, notes, selectedPackageDishesSummary, dt);
    }

    // in printLastEventReceipt():
    private void printLastEventReceipt() {
        if (lastEventReservationId <= 0) {
            showWarningAlert("No completed event reservation available to print yet.");
            return;
        }
        DocumentContext ctx = buildEventContext(
                String.valueOf(lastEventReservationId),
                lastEventInvoiceNumber != null ? lastEventInvoiceNumber : "N/A",
                lastEventName, lastEventContact, lastEventAddress, lastEventTime,
                lastEventPackageName, lastEventPrice, lastEventPaymentMethod, lastEventPaymentType,
                lastEventAmountPaid, lastEventBalance, lastEventNotes, lastEventDishesSummary,
                lastEventDateTime);
        VBox receiptNode = DocumentPrinter.buildReceiptNode(ctx);
        DocumentPrinter.showPrintableDocument(receiptNode, "Receipt — Reservation #" + lastEventReservationId,
                DocumentPrinter.RECEIPT_WIDTH, DocumentPrinter.PrintPaperType.THERMAL_80MM_RECEIPT);
    }

    // in printLastEventInvoice():
    private void printLastEventInvoice() {
        if (lastEventReservationId <= 0) {
            showWarningAlert("No completed event reservation available to invoice yet.");
            return;
        }
        DocumentContext ctx = buildEventContext(
                String.valueOf(lastEventReservationId),
                lastEventInvoiceNumber != null ? lastEventInvoiceNumber : "N/A",
                lastEventName, lastEventContact, lastEventAddress, lastEventTime,
                lastEventPackageName, lastEventPrice, lastEventPaymentMethod, lastEventPaymentType,
                lastEventAmountPaid, lastEventBalance, lastEventNotes, lastEventDishesSummary,
                lastEventDateTime);
        VBox invoiceNode = DocumentPrinter.buildSalesInvoiceNode(ctx);
        DocumentPrinter.showPrintableDocument(invoiceNode, "Sales Invoice — Reservation #" + lastEventReservationId,
                DocumentPrinter.INVOICE_WIDTH, DocumentPrinter.PrintPaperType.A4_SHEET);
    }

    /**
     * Assembles a DocumentContext for an EVENT reservation (unsaved preview or saved reprint).
     * Event reservations don't have per-item lines like an order does — the
     * "item" is the package itself, with the chosen dishes listed as notes
     * underneath, mirroring how CartItem packaging notes are rendered.
     */
    private DocumentContext buildEventContext(String documentId, String invoiceNumber,
                                              String name, String contact, String address, String time,
                                              String packageName, double price,
                                              String paymentMethod, String paymentType,
                                              double amountPaid, double balance,
                                              String notes, String dishesSummary,
                                              LocalDateTime dateTime) {
        DocumentContext ctx = new DocumentContext();
        ctx.idLabel        = "Reservation ID";
        ctx.documentId     = documentId;
        ctx.invoiceNumber  = invoiceNumber;
        ctx.recipientName  = name;
        ctx.phone          = contact;
        ctx.address        = address;
        ctx.contextWord    = "Event";
        ctx.scheduledTime  = time;
        ctx.dateTime       = dateTime != null ? dateTime : LocalDateTime.now();
        ctx.paymentMethod  = paymentMethod;
        ctx.reference      = "";
        ctx.showAmountPaidBalance = true;
        ctx.amountReceived = amountPaid;
        ctx.balance        = balance;
        ctx.total          = price;
        ctx.notes          = notes;
        ctx.itemsSectionLabel = "Package Details:";
        ctx.detailsBoxHeader  = "Event Details:";
        ctx.thankYouMessage   = "Thank You For Choosing Us For Your Event!";
        ctx.extraFields.add(new String[]{"Payment Type:", paymentType});

        List<String> dishNotes = new ArrayList<>();
        if (dishesSummary != null && !dishesSummary.isEmpty()) {
            for (String line : dishesSummary.split("\n")) {
                if (!line.isBlank()) dishNotes.add(line.trim());
            }
        }
        ctx.items = new ArrayList<>();
        ctx.items.add(new ReceiptItem(packageName, 1, price, price, dishNotes));
        return ctx;
    }

    // ── Print Receipt / Sales Invoice — FOOD reservations ────────────────────

    @FXML
    private void handlePrintFoodReceipt() {
        if (!foodCartItems.isEmpty()) {
            printFoodReceiptFromCurrentCart();
        } else if (lastFoodReservationId > 0 && !lastFoodItems.isEmpty()) {
            printLastFoodReceipt();
        } else {
            showWarningAlert("Cart is empty! Nothing to print.");
        }
    }

    @FXML
    private void handleGenerateFoodInvoice() {
        if (!foodCartItems.isEmpty()) {
            printFoodInvoiceFromCurrentCart();
        } else if (lastFoodReservationId > 0 && !lastFoodItems.isEmpty()) {
            printLastFoodInvoice();
        } else {
            showWarningAlert("Cart is empty! Nothing to invoice.");
        }
    }

    /** Builds a receipt PREVIEW from whatever is currently in the food cart (not yet saved). */
    // in printFoodReceiptFromCurrentCart():
    private void printFoodReceiptFromCurrentCart() {
        String name = foodNameField.getText().trim();
        if (name.isEmpty()) {
            showWarningAlert("Please enter the customer name before printing.");
            return;
        }
        DocumentContext ctx = buildFoodContext("PREVIEW", "PREVIEW",
                name, foodContactField.getText().trim(), foodAddressField.getText().trim(),
                foodTimeField.getText().trim(),
                foodPaymentComboBox.getValue() == null ? "Cash" : foodPaymentComboBox.getValue(),
                "Full".equals(foodPaymentfullORdown.getValue()) ? "Full" : "Down",
                readDoubleOrZero(foodAmountPaidField),
                foodNotesField.getText().trim(),
                LocalDateTime.now(), foodCartItems);
        VBox receiptNode = DocumentPrinter.buildReceiptNode(ctx);
        DocumentPrinter.showPrintableDocument(receiptNode, "Receipt Preview (Unsaved Reservation)",
                DocumentPrinter.RECEIPT_WIDTH, DocumentPrinter.PrintPaperType.THERMAL_80MM_RECEIPT);
    }

    // in printFoodInvoiceFromCurrentCart():
    private void printFoodInvoiceFromCurrentCart() {
        String name = foodNameField.getText().trim();
        if (name.isEmpty()) {
            showWarningAlert("Please enter the customer name before generating the invoice.");
            return;
        }
        DocumentContext ctx = buildFoodContext("PREVIEW", "PREVIEW",
                name, foodContactField.getText().trim(), foodAddressField.getText().trim(),
                foodTimeField.getText().trim(),
                foodPaymentComboBox.getValue() == null ? "Cash" : foodPaymentComboBox.getValue(),
                "Full".equals(foodPaymentfullORdown.getValue()) ? "Full" : "Down",
                readDoubleOrZero(foodAmountPaidField),
                foodNotesField.getText().trim(),
                LocalDateTime.now(), foodCartItems);
        VBox invoiceNode = DocumentPrinter.buildSalesInvoiceNode(ctx);
        DocumentPrinter.showPrintableDocument(invoiceNode, "Sales Invoice Preview (Unsaved Reservation)",
                DocumentPrinter.INVOICE_WIDTH, DocumentPrinter.PrintPaperType.A4_SHEET);
    }

    // in printLastFoodReceipt():
    private void printLastFoodReceipt() {
        if (lastFoodReservationId <= 0 || lastFoodItems.isEmpty()) {
            showWarningAlert("No completed food reservation available to print yet.");
            return;
        }
        DocumentContext ctx = buildFoodContext(
                String.valueOf(lastFoodReservationId),
                lastFoodInvoiceNumber != null ? lastFoodInvoiceNumber : "N/A",
                lastFoodName, lastFoodContact, lastFoodAddress, lastFoodTime,
                lastFoodPaymentMethod, lastFoodPaymentType, lastFoodAmountPaid,
                lastFoodNotes, lastFoodDateTime, lastFoodItems);
        VBox receiptNode = DocumentPrinter.buildReceiptNode(ctx);
        DocumentPrinter.showPrintableDocument(receiptNode, "Receipt — Reservation #" + lastFoodReservationId,
                DocumentPrinter.RECEIPT_WIDTH, DocumentPrinter.PrintPaperType.THERMAL_80MM_RECEIPT);
    }

    // in printLastFoodInvoice():
    private void printLastFoodInvoice() {
        if (lastFoodReservationId <= 0 || lastFoodItems.isEmpty()) {
            showWarningAlert("No completed food reservation available to invoice yet.");
            return;
        }
        DocumentContext ctx = buildFoodContext(
                String.valueOf(lastFoodReservationId),
                lastFoodInvoiceNumber != null ? lastFoodInvoiceNumber : "N/A",
                lastFoodName, lastFoodContact, lastFoodAddress, lastFoodTime,
                lastFoodPaymentMethod, lastFoodPaymentType, lastFoodAmountPaid,
                lastFoodNotes, lastFoodDateTime, lastFoodItems);
        VBox invoiceNode = DocumentPrinter.buildSalesInvoiceNode(ctx);
        DocumentPrinter.showPrintableDocument(invoiceNode, "Sales Invoice — Reservation #" + lastFoodReservationId,
                DocumentPrinter.INVOICE_WIDTH, DocumentPrinter.PrintPaperType.A4_SHEET);
    }

    /** Assembles a DocumentContext for a FOOD reservation (preview or reprint). */
    private DocumentContext buildFoodContext(String documentId, String invoiceNumber,
                                             String name, String contact, String address, String time,
                                             String paymentMethod, String paymentType, double amountPaid,
                                             String notes, LocalDateTime dateTime, List<FoodCartItem> items) {
        double total = items.stream().mapToDouble(FoodCartItem::getSubtotal).sum();
        double balance = "Down".equals(paymentType) ? Math.max(0, total - amountPaid) : 0;
        double paidAmount = "Down".equals(paymentType) ? amountPaid : total;

        DocumentContext ctx = new DocumentContext();
        ctx.idLabel        = "Reservation ID";
        ctx.documentId     = documentId;
        ctx.invoiceNumber  = invoiceNumber;
        ctx.recipientName  = name;
        ctx.phone          = contact;
        ctx.address        = address;
        ctx.contextWord    = "Delivery";
        ctx.scheduledTime  = time;
        ctx.dateTime       = dateTime != null ? dateTime : LocalDateTime.now();
        ctx.paymentMethod  = paymentMethod;
        ctx.reference      = "";
        ctx.showAmountPaidBalance = true;
        ctx.amountReceived = paidAmount;
        ctx.balance        = balance;
        ctx.total          = total;
        ctx.notes          = notes;
        ctx.thankYouMessage = "Thank You For Your Reservation!";
        ctx.extraFields.add(new String[]{"Payment Type:", paymentType});
        ctx.items = toReceiptItems(items);
        return ctx;
    }

    private List<ReceiptItem> toReceiptItems(List<FoodCartItem> items) {
        List<ReceiptItem> result = new ArrayList<>();
        for (FoodCartItem ci : items) {
            List<String> notes = new ArrayList<>();
            if (ci.hasPackaging()) {
                for (ReservationPackagingItem sp : ci.getSelectedPackaging()) {
                    notes.add(String.format("+ %s (%.0f %s)", sp.getName(), sp.getQuantity(), sp.getUnit()));
                }
            }
            result.add(new ReceiptItem(ci.getName(), ci.getQuantity(), ci.getPrice(), ci.getSubtotal(), notes));
        }
        return result;
    }

    private double readDoubleOrZero(TextField field) {
        if (field == null) return 0;
        try { return Double.parseDouble(field.getText().trim()); }
        catch (Exception e) { return 0; }
    }

    // ── Packaging selection persistence ─────────────────────────────────────
    /**
     * Persists the packaging chosen per cart item to reservation_packaging.
     *
     * This intentionally does NOT touch inventory stock — no quantity is
     * deducted here. Stock is only deducted once the reservation is marked
     * Completed (see HomeController.deductPackagingForFoodReservation()),
     * mirroring how ingredient stock for food reservations is already
     * (correctly) deducted only on completion via
     * HomeController.deductInventoryForFoodReservation().
     *
     * Previously this method deducted stock immediately at creation time,
     * which was wrong: a reservation that was later cancelled would have
     * already had its packaging deducted with no way to reverse it. Moving
     * the actual deduction to completion-time fixes that.
     */
    private void savePackagingSelections(int reservationId) {
        if (foodCartItems.isEmpty()) return;

        List<ReservationDAO.PackagingItem> items = new ArrayList<>();
        for (FoodCartItem ci : foodCartItems) {
            for (ReservationPackagingItem rpi : ci.getSelectedPackaging()) {
                double totalQty = rpi.getQuantity() * ci.getQuantity();
                items.add(new ReservationDAO.PackagingItem(rpi.getId(), totalQty));
            }
        }
        if (!items.isEmpty())
            reservationDAO.saveReservationPackaging(reservationId, items);
    }

    // ── Clear / reset ──────────────────────────────────────────────────────
    @FXML
    private void handleClear() {
        String selected = typeComboBox.getValue();
        if (selected == null) selected = "Food";
        resetAll();
        showReservationType(selected, false);
    }

    private void resetAll() {
        if (eventForm != null) { eventForm.setVisible(false); eventForm.setManaged(false); }
        if (foodForm != null)  { foodForm.setVisible(false);  foodForm.setManaged(false); }

        if (eventNameField != null)     eventNameField.clear();
        if (eventDatePicker != null)    eventDatePicker.setValue(null);
        if (eventTimeField != null)     eventTimeField.clear();
        if (eventAddressField != null)  eventAddressField.clear();
        if (eventContactField != null)  eventContactField.clear();
        if (eventGuestsField != null) {
            eventGuestsField.clear();
            eventGuestsField.setStyle(fieldStyle("#e5e7eb"));
        }
        if (eventPaymentComboBox != null) {
            eventPaymentComboBox.setValue(null);
            eventPaymentComboBox.setVisible(false);
            eventPaymentComboBox.setManaged(false);
            stylePaymentCombo(eventPaymentComboBox, null);
        }
        if (eventPaymentfullORdown != null) {
            eventPaymentfullORdown.setValue(null);
            eventPaymentfullORdown.setVisible(false);
            eventPaymentfullORdown.setManaged(false);
            stylePaymentCombo(eventPaymentfullORdown, null);
        }
        if (eventAmountPaidField != null) {
            eventAmountPaidField.clear();
            eventAmountPaidField.setVisible(false);
            eventAmountPaidField.setManaged(false);
            eventAmountPaidField.setUserData(null);
        }
        if (eventBalanceLabel != null) {
            eventBalanceLabel.setText("");
            eventBalanceLabel.setVisible(false);
            eventBalanceLabel.setManaged(false);
        }
        if (eventPackageField != null)  eventPackageField.clear();
        if (eventNotesField != null)    eventNotesField.clear();

        if (foodNameField != null)      foodNameField.clear();
        if (foodDatePicker != null)     foodDatePicker.setValue(null);
        if (foodTimeField != null)      foodTimeField.clear();
        if (foodAddressField != null)   foodAddressField.clear();
        if (foodContactField != null)   foodContactField.clear();
        if (foodPaymentComboBox != null) {
            foodPaymentComboBox.setValue(null);
            stylePaymentCombo(foodPaymentComboBox, null);
        }
        if (foodPackageField != null)   foodPackageField.clear();
        if (foodNotesField != null)     foodNotesField.clear();
        if (foodPaymentfullORdown != null) {
            foodPaymentfullORdown.setValue(null);
            stylePaymentCombo(foodPaymentfullORdown, null);
        }
        if (foodAmountPaidField != null) {
            foodAmountPaidField.clear();
            foodAmountPaidField.setVisible(false);
            foodAmountPaidField.setManaged(false);
            foodAmountPaidField.setUserData(null);
        }
        if (foodBalanceLabel != null) {
            foodBalanceLabel.setText("");
            foodBalanceLabel.setVisible(false);
            foodBalanceLabel.setManaged(false);
        }

        selectedPackageNumber    = 0;
        selectedPackageName      = "";
        selectedPackagePrice     = 0;
        selectedPackageMaxGuests = 0;
        customOrderSummary       = "";
        selectedPackageDishesSummary = "";
        selectedFoodIdsWithQty.clear();
        selectedFoodItemsList.clear();
        foodCartItems.clear();

        if (foodOrderPanel != null) foodOrderPanel.getChildren().clear();
    }

    private void openDishPickerForPackage(PackageDAO.Package pkg) {
        List<PackageRequirementDAO.Requirement> requirements =
                PackageRequirementDAO.getRequirementsForPackage(pkg.id);

        if (requirements.isEmpty()) {
            selectedPackageDishesSummary = "";
            return; // no structured requirements defined for this package
        }

        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Choose Dishes — " + pkg.packageName);
        stage.setResizable(true);

        VBox root = new VBox(14);
        root.setStyle("-fx-padding: 24; -fx-background-color: #616161;");

        Label header = new Label("🍽  Choose Dishes for " + pkg.packageName);
        header.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        Label subheader = new Label("Select the required number of dishes from each category below.");
        subheader.setStyle("-fx-font-size: 12px; -fx-text-fill: #ffffff;");
        subheader.setWrapText(true);
        Separator dishSeparator = new Separator();
        dishSeparator.setStyle("-fx-background-color: #ffffff;");
        root.getChildren().addAll(header, subheader, dishSeparator);

        Label errorLabel = new Label("");
        errorLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");

        Map<Integer, List<CheckBox>> checkboxesByCategory = new HashMap<>();

        for (PackageRequirementDAO.Requirement req : requirements) {
            VBox catBox = new VBox(8);
            catBox.setStyle(
                    "-fx-background-color: #F2F2F2; -fx-border-color: #000000;" +
                            "-fx-border-width: 2; -fx-border-radius: 10; " +
                            "-fx-background-radius: 10; -fx-padding: 14;");

            Label catLabel = new Label(req.categoryName + "   (Choose " + req.quantityRequired + ")");
            catLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            catBox.getChildren().add(catLabel);

            List<FoodOption> foods = getFoodsByCategoryId(req.categoryId);
            List<CheckBox> checks = new ArrayList<>();
            checkboxesByCategory.put(req.categoryId, checks);

            if (foods.isEmpty()) {
                Label none = new Label("No dishes available in this category yet.");
                none.setStyle("-fx-font-size: 12px; -fx-text-fill: #000000; -fx-font-style: italic; -fx-font-weight: bold;");
                catBox.getChildren().add(none);
            } else {
                int maxAllowed = req.quantityRequired;
                for (FoodOption food : foods) {
                    CheckBox cb = new CheckBox(food.name);
                    cb.setUserData(food);
                    cb.setStyle("-fx-font-size: 12px; -fx-text-fill: #000000; -fx-font-weight: bold;");
                    cb.selectedProperty().addListener((obs, wasSelected, isNowSelected) -> {
                        long checkedCount = checks.stream().filter(CheckBox::isSelected).count();
                        if (isNowSelected && checkedCount > maxAllowed) {
                            cb.setSelected(false);
                            errorLabel.setText("You can only choose " + maxAllowed +
                                    " from " + req.categoryName + ".");
                        } else {
                            errorLabel.setText("");
                        }
                    });
                    checks.add(cb);
                    catBox.getChildren().add(cb);
                }
            }
            root.getChildren().add(catBox);
        }

        root.getChildren().add(errorLabel);

        Button confirmBtn = new Button("✔ Confirm Selection");
        confirmBtn.setStyle(
                "-fx-background-color: #22c55e; -fx-text-fill: white; -fx-font-weight: bold;" +
                        "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 10 20; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setStyle(
                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151; -fx-font-size: 13px;" +
                        "-fx-background-radius: 8; -fx-padding: 10 20; -fx-cursor: hand;");

        confirmBtn.setOnAction(e -> {
            for (PackageRequirementDAO.Requirement req : requirements) {
                List<CheckBox> checks = checkboxesByCategory.get(req.categoryId);
                long selectedCount = checks.stream().filter(CheckBox::isSelected).count();
                if (selectedCount != req.quantityRequired) {
                    errorLabel.setText("Please choose exactly " + req.quantityRequired +
                            " from " + req.categoryName + ".");
                    return;
                }
            }

            StringBuilder summary = new StringBuilder();
            for (PackageRequirementDAO.Requirement req : requirements) {
                List<CheckBox> checks = checkboxesByCategory.get(req.categoryId);
                List<String> chosenNames = new ArrayList<>();
                for (CheckBox cb : checks) {
                    if (cb.isSelected()) {
                        FoodOption fo = (FoodOption) cb.getUserData();
                        chosenNames.add(fo.name);
                    }
                }
                summary.append(req.categoryName).append(": ")
                        .append(String.join(", ", chosenNames)).append("\n");
            }
            selectedPackageDishesSummary = summary.toString().trim();
            stage.close();
        });

        cancelBtn.setOnAction(e -> {
            selectedPackageDishesSummary = "";
            stage.close();
        });

        HBox btnRow = new HBox(10, confirmBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().add(btnRow);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #616161; -fx-background: #616161;");

        stage.setScene(new Scene(scroll, 480, 620));
        stage.showAndWait();
    }

    private List<FoodOption> getFoodsByCategoryId(int categoryId) {
        List<FoodOption> list = new ArrayList<>();
        String sql = "SELECT id, name FROM foods WHERE category_id = ? ORDER BY name ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(new FoodOption(rs.getInt("id"), rs.getString("name")));
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // ── Utility ────────────────────────────────────────────────────────────
    private void setStageIcon(Stage stage, String imageFileName) {
        java.net.URL iconUrl = getClass().getResource(
                "/com/example/orderingsystem/Zeny's & Kids Cuisine Image/" + imageFileName);
        if (iconUrl != null) {
            stage.getIcons().setAll(new Image(iconUrl.toExternalForm()));
        }
    }

    private void setAlertIcon(Alert alert, String imageFileName) {
        alert.setOnShown(event -> {
            if (alert.getDialogPane().getScene().getWindow() instanceof Stage stage) {
                setStageIcon(stage, imageFileName);
            }
        });
    }

    private void showWarningAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        setAlertIcon(alert, "Warning.png");
        alert.show();
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}