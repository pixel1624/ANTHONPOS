package com.example.orderingsystem.Reservation;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javafx.scene.control.SpinnerValueFactory;

public class ReservationController {

    // Type selector
    @FXML private ComboBox<String> typeComboBox;

    // Event form fields
    @FXML private VBox eventForm;
    @FXML private TextField eventNameField;
    @FXML private DatePicker eventDatePicker;
    @FXML private TextField eventTimeField;
    @FXML private TextField eventAddressField;
    @FXML private TextField eventContactField;
    @FXML private TextField eventGuestsField;
    @FXML private ComboBox<String> eventPaymentComboBox;
    @FXML private ComboBox<String> eventPaymentfullORdown;   // ← kept
    @FXML private TextField eventAmountPaidField;            // ← NEW
    @FXML private Label    eventBalanceLabel;                // ← NEW
    @FXML private TextField eventPackageField;
    @FXML private TextArea  eventNotesField;

    // Food form fields
    @FXML private VBox foodForm;
    @FXML private TextField foodNameField;
    @FXML private DatePicker foodDatePicker;
    @FXML private TextField foodTimeField;
    @FXML private TextField foodAddressField;
    @FXML private TextField foodContactField;
    @FXML private ComboBox<String> foodPaymentComboBox;
    @FXML private TextField foodPackageField;
    @FXML private TextArea  foodNotesField;

    private final ReservationDAO reservationDAO = new ReservationDAO();
    private int    selectedPackageNumber  = 0;
    private String selectedPackageName    = "";
    private double selectedPackagePrice   = 0;
    private String customOrderSummary     = "";
    private int    selectedPackageMaxGuests = 0;

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^(1[0-2]|0?[1-9]):[0-5]\\d\\s?(AM|PM|am|pm)$");

    private static final String[][] DISHES = {
            {"Fried Chicken", "180"}, {"Spaghetti", "150"},
            {"Grilled Pork Belly", "220"}, {"Beef Caldereta", "200"},
            {"Fish Fillet", "170"}, {"Chicken Adobo", "160"}
    };
    private static final String[][] DESSERTS = {
            {"Leche Flan", "80"}, {"Buko Pandan", "75"},
            {"Mango Float", "90"}, {"Halo-Halo", "100"},
            {"Turon", "50"}, {"Maja Blanca", "70"}
    };
    private static final String[][] DRINKS = {
            {"Iced Tea", "60"}, {"Lemonade", "65"},
            {"Soda", "50"}, {"Buko Juice", "70"},
            {"Coffee", "80"}, {"Bottled Water", "30"}
    };

    // {Name, Price, Dishes, Description, MaxGuests}
    private static final String[][] PACKAGES = {
            {"Package 1", "3500", "3 dishes",
                    "Good for up to 30 guests\n• 1 Soup\n• 1 Main Dish\n• 1 Dessert\n• Free venue setup\n• 3 hours event",
                    "30"},
            {"Package 2", "5500", "5 dishes",
                    "Good for up to 50 guests\n• 1 Soup\n• 2 Main Dishes\n• 1 Side Dish\n• 1 Dessert\n• Free venue setup\n• 4 hours event",
                    "50"},
            {"Package 3", "8000", "6 dishes",
                    "Good for up to 80 guests\n• 2 Soups\n• 2 Main Dishes\n• 1 Side Dish\n• 1 Dessert\n• Free venue setup\n• 5 hours event\n• Free 1 round of drinks",
                    "80"},
            {"Package 4", "12000", "8 dishes",
                    "Good for up to 120 guests\n• 2 Soups\n• 3 Main Dishes\n• 1 Side Dish\n• 2 Desserts\n• Free venue setup\n• 6 hours event\n• Free drinks\n• Free cake",
                    "120"},
            {"Package 5", "18000", "10 dishes",
                    "Good for up to 180 guests\n• 2 Soups\n• 4 Main Dishes\n• 2 Side Dishes\n• 2 Desserts\n• Premium venue setup\n• 8 hours event\n• Free drinks\n• Free cake\n• Free photographer",
                    "180"},
            {"Package 6", "25000", "12 dishes",
                    "Good for up to 250 guests\n• 3 Soups\n• 4 Main Dishes\n• 3 Side Dishes\n• 2 Desserts\n• Premium venue setup\n• 10 hours event\n• Free drinks\n• Free cake\n• Free photographer\n• Free host/emcee",
                    "250"}
    };

    // ── Initialize ───────────────────────────────────────────────────
    @FXML
    public void initialize() {
        typeComboBox.getItems().addAll("Event", "Food");
        eventPaymentComboBox.getItems().addAll("Cash", "GCash");
        eventPaymentfullORdown.getItems().addAll("Full", "Down");
        foodPaymentComboBox.getItems().addAll("Cash", "GCash");

        typeComboBox.setOnAction(e -> {
            String selected = typeComboBox.getValue();
            resetAll();
            if ("Event".equals(selected)) {
                eventForm.setVisible(true);
                eventForm.setManaged(true);
            } else if ("Food".equals(selected)) {
                foodForm.setVisible(true);
                foodForm.setManaged(true);
            }
        });

        setupDatePicker(eventDatePicker);
        setupDatePicker(foodDatePicker);

        // Only allow + and numbers for contact fields
        foodContactField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[+0-9]*") || newVal.length() > 11)
                foodContactField.setText(oldVal);
        });
        eventContactField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[+0-9]*") || newVal.length() > 11)
                eventContactField.setText(oldVal);
        });

        // Warn if guests exceed package max
        eventGuestsField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (selectedPackageMaxGuests > 0 && !newVal.isEmpty()) {
                try {
                    int guests = Integer.parseInt(newVal);
                    if (guests > selectedPackageMaxGuests) {
                        eventGuestsField.setStyle(
                                "-fx-font-size: 14px; -fx-background-radius: 10;" +
                                        "-fx-border-radius: 10; -fx-border-color: #e74c3c; -fx-padding: 10;");
                    } else {
                        eventGuestsField.setStyle(
                                "-fx-font-size: 14px; -fx-background-radius: 10;" +
                                        "-fx-border-radius: 10; -fx-border-color: #e5e7eb; -fx-padding: 10;");
                    }
                } catch (NumberFormatException ignored) {}
            }
        });
    }

    private void setupDatePicker(DatePicker dp) {
        dp.setDayCellFactory(picker -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (date.isBefore(LocalDate.now())) {
                    setDisable(true);
                    setStyle("-fx-background-color: #eeeeee;");
                }
            }
        });
    }

    // ── Clock Popups ─────────────────────────────────────────────────
    @FXML private void handleOpenClock()     { openClockPopup(eventTimeField); }
    @FXML private void handleOpenFoodClock() { openClockPopup(foodTimeField);  }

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

        hourSpinner.setPrefWidth(80);   hourSpinner.setPrefHeight(44);
        hourSpinner.setStyle("-fx-font-size: 16px;"); hourSpinner.setEditable(true);
        minuteSpinner.setPrefWidth(80); minuteSpinner.setPrefHeight(44);
        minuteSpinner.setStyle("-fx-font-size: 16px;"); minuteSpinner.setEditable(true);

        ToggleGroup amPmGroup = new ToggleGroup();
        ToggleButton amBtn = new ToggleButton("AM");
        ToggleButton pmBtn = new ToggleButton("PM");
        amBtn.setToggleGroup(amPmGroup); pmBtn.setToggleGroup(amPmGroup);
        amBtn.setSelected(true);
        amBtn.setPrefWidth(60); amBtn.setPrefHeight(44);
        pmBtn.setPrefWidth(60); pmBtn.setPrefHeight(44);
        amBtn.setStyle("-fx-font-size: 14px; -fx-background-radius: 8;");
        pmBtn.setStyle("-fx-font-size: 14px; -fx-background-radius: 8;");

        HBox amPmBox = new HBox(4, amBtn, pmBtn);
        amPmBox.setAlignment(Pos.CENTER);

        Label colonLabel = new Label(":");
        colonLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        HBox spinnerRow = new HBox(8, hourSpinner, colonLabel, minuteSpinner, amPmBox);
        spinnerRow.setAlignment(Pos.CENTER);

        Button confirmBtn = new Button("Set Time");
        confirmBtn.setPrefWidth(180); confirmBtn.setPrefHeight(44);
        confirmBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-size: 14px; -fx-font-weight: bold; -fx-background-radius: 10;");
        confirmBtn.setOnAction(e -> {
            int hour   = hourSpinner.getValue();
            int minute = minuteSpinner.getValue();
            String amPm = amBtn.isSelected() ? "AM" : "PM";
            targetField.setText(hour + ":" + String.format("%02d", minute) + " " + amPm);
            clockStage.close();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefWidth(180); cancelBtn.setPrefHeight(44);
        cancelBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 14px; -fx-background-radius: 10;");
        cancelBtn.setOnAction(e -> clockStage.close());

        HBox buttonRow = new HBox(8, confirmBtn, cancelBtn);
        buttonRow.setAlignment(Pos.CENTER);

        Label titleLabel = new Label("Select Time");
        titleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        VBox layout = new VBox(20, titleLabel, spinnerRow, buttonRow);
        layout.setAlignment(Pos.CENTER);
        layout.setStyle("-fx-background-color: #ffffff; -fx-padding: 30;" +
                "-fx-background-radius: 14; -fx-border-radius: 14; -fx-border-color: #e5e7eb;");

        Scene scene = new Scene(layout, 420, 200);
        scene.setFill(null);
        clockStage.setScene(scene);
        clockStage.showAndWait();
    }

    // ── Payment Type Changed ─────────────────────────────────────────
    @FXML
    private void handlePaymentTypeChanged() {
        String selected = eventPaymentfullORdown.getValue();
        boolean isDown = "Down".equals(selected);

        eventAmountPaidField.setVisible(isDown);
        eventAmountPaidField.setManaged(isDown);
        eventBalanceLabel.setVisible(isDown);
        eventBalanceLabel.setManaged(isDown);

        if (isDown) {
            // Attach live balance listener only once by checking tag
            if (eventAmountPaidField.getUserData() == null) {
                eventAmountPaidField.setUserData("listenerAttached");
                eventAmountPaidField.textProperty().addListener(
                        (obs, oldVal, newVal) -> updateBalanceLabel());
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
                eventBalanceLabel.setText("Amount paid exceeds package price!");
                eventBalanceLabel.setStyle(
                        "-fx-font-size: 13px; -fx-text-fill: #dc2626; -fx-font-weight: bold;");
            } else {
                eventBalanceLabel.setText("Balance: ₱" + String.format("%,.2f", balance));
                eventBalanceLabel.setStyle(
                        "-fx-font-size: 13px; -fx-text-fill: #d97706; -fx-font-weight: bold;");
            }
        } catch (NumberFormatException e) {
            eventBalanceLabel.setText("Enter a valid amount");
            eventBalanceLabel.setStyle(
                    "-fx-font-size: 13px; -fx-text-fill: #9ca3af; -fx-font-weight: bold;");
        }
    }

    // ── Event Package Popup ──────────────────────────────────────────
    @FXML
    private void handleChoosePackage() {
        Stage pkgStage = new Stage();
        pkgStage.initModality(Modality.APPLICATION_MODAL);
        pkgStage.setTitle("Choose a Package");

        VBox mainLayout = new VBox(16);
        mainLayout.setStyle("-fx-padding: 24; -fx-background-color: #f4f6fb;");

        Label title = new Label("Select a Package");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        mainLayout.getChildren().add(title);

        for (int i = 0; i < PACKAGES.length; i++) {
            final int index = i;
            String[] pkg = PACKAGES[i];
            int maxGuests = Integer.parseInt(pkg[4]);

            VBox card = new VBox(8);
            card.setStyle("-fx-background-color: #ffffff;" +
                    "-fx-border-color: #e5e7eb; -fx-border-width: 1;" +
                    "-fx-padding: 16; -fx-border-radius: 10; -fx-background-radius: 10;");

            HBox headerRow = new HBox();
            headerRow.setAlignment(Pos.CENTER_LEFT);
            Label pkgName  = new Label(pkg[0]);
            pkgName.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            Label pkgPrice = new Label("₱" + String.format("%,.0f", Double.parseDouble(pkg[1])));
            pkgPrice.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");
            HBox.setHgrow(pkgName, Priority.ALWAYS);
            headerRow.getChildren().addAll(pkgName, pkgPrice);

            Label dishes     = new Label("🍽 " + pkg[2] + "   👥 Up to " + maxGuests + " guests");
            dishes.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");
            Label inclusions = new Label(pkg[3]);
            inclusions.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151;");
            inclusions.setWrapText(true);

            Button selectBtn = new Button("Select this Package");
            selectBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                    "-fx-font-size: 13px; -fx-font-weight: bold;" +
                    "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");
            selectBtn.setOnAction(e -> {
                selectedPackageNumber   = index + 1;
                selectedPackageName     = pkg[0];
                selectedPackagePrice    = Double.parseDouble(pkg[1]);
                selectedPackageMaxGuests = maxGuests;


                eventGuestsField.setText(String.valueOf(maxGuests));
                eventGuestsField.setStyle("-fx-font-size: 14px; -fx-background-radius: 10;" +
                        "-fx-border-radius: 10; -fx-border-color: #e5e7eb; -fx-padding: 10;");
                eventPackageField.setText(pkg[0] + " — ₱" +
                        String.format("%,.0f", selectedPackagePrice) +
                        " (Up to " + maxGuests + " guests)");

                eventPaymentComboBox.setVisible(true);
                eventPaymentComboBox.setManaged(true);
                eventPaymentfullORdown.setVisible(true);
                eventPaymentfullORdown.setManaged(true);

                // Refresh balance label if Down is already selected
                if ("Down".equals(eventPaymentfullORdown.getValue())) updateBalanceLabel();
                pkgStage.close();
            });

            card.getChildren().addAll(headerRow, dishes, inclusions, selectBtn);
            mainLayout.getChildren().add(card);
        }

        mainLayout.getChildren().add(new Separator());

        VBox customCard = new VBox(8);
        customCard.setStyle("-fx-background-color: #ffffff;" +
                "-fx-border-color: #000; -fx-border-width: 2;" +
                "-fx-padding: 16; -fx-border-radius: 10; -fx-background-radius: 10;");
        Label customTitle    = new Label(" Custom Package");
        customTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #000;");
        Label customSubtitle = new Label("For groups exceeding 250 guests or special requirements");
        customSubtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");
        customSubtitle.setWrapText(true);
        Button customBtn = new Button("Create Custom Package");
        customBtn.setStyle("-fx-background-color: #000; -fx-text-fill: white;" +
                "-fx-font-size: 13px; -fx-font-weight: bold;" +
                "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");
        customBtn.setOnAction(e -> { pkgStage.close(); handleCreateCustomPackage(); });
        customCard.getChildren().addAll(customTitle, customSubtitle, customBtn);
        mainLayout.getChildren().add(customCard);

        ScrollPane scroll = new ScrollPane(mainLayout);
        scroll.setFitToWidth(true);
        pkgStage.setScene(new Scene(scroll, 500, 620));
        pkgStage.showAndWait();
    }

    // ── Custom Package Popup ─────────────────────────────────────────
    private void handleCreateCustomPackage() {
        Stage customStage = new Stage();
        customStage.initModality(Modality.APPLICATION_MODAL);
        customStage.setTitle("Create Custom Package");
        customStage.setResizable(false);

        Label title    = new Label("Custom Package");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        Label subtitle = new Label("For large groups or special requirements exceeding Package 6.");
        subtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");
        subtitle.setWrapText(true);

        Label nameLabel = new Label("Package Name");
        nameLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
        TextField nameField = new TextField();
        nameField.setPromptText("e.g. VIP Package, Grand Package...");
        nameField.setPrefHeight(40);
        nameField.setStyle("-fx-font-size: 13px; -fx-background-radius: 8;" +
                "-fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");

        Label guestsLabel = new Label("Expected Number of Guests");
        guestsLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
        TextField guestsField = new TextField();
        guestsField.setPromptText("e.g. 300");
        guestsField.setPrefHeight(40);
        guestsField.setStyle("-fx-font-size: 13px; -fx-background-radius: 8;" +
                "-fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");
        guestsField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*")) guestsField.setText(oldVal);
        });

        Label detailsLabel = new Label("Package Details / Inclusions");
        detailsLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
        TextArea detailsArea = new TextArea();
        detailsArea.setPromptText("Describe what's included in this package...");
        detailsArea.setPrefHeight(120);
        detailsArea.setWrapText(true);
        detailsArea.setStyle("-fx-font-size: 13px; -fx-background-radius: 8;" +
                "-fx-border-radius: 8; -fx-border-color: #e5e7eb; -fx-padding: 8;");

        Label noteLabel = new Label("Note: This is for testing only. Price and database saving will be added later.");
        noteLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #9ca3af;");
        noteLabel.setWrapText(true);

        Button confirmBtn = new Button("Use This Package");
        confirmBtn.setPrefHeight(40);
        confirmBtn.setStyle("-fx-background-color: #f59e0b; -fx-text-fill: white;" +
                "-fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 8; -fx-padding: 8 20;");
        confirmBtn.setOnAction(e -> {
            String pkgName  = nameField.getText().trim();
            String guests   = guestsField.getText().trim();
            String details  = detailsArea.getText().trim();
            if (pkgName.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Missing Info");
                alert.setHeaderText(null);
                alert.setContentText("Please enter a package name.");
                alert.showAndWait();
                return;
            }
            selectedPackageNumber    = 99;
            selectedPackageName      = pkgName;
            selectedPackagePrice     = 0;
            selectedPackageMaxGuests = guests.isEmpty() ? 9999 : Integer.parseInt(guests);
            if (!guests.isEmpty()) eventGuestsField.setText(guests);
            eventPackageField.setText("✨ " + pkgName +
                    (guests.isEmpty()   ? "" : " (" + guests + " guests)") +
                    (details.isEmpty()  ? "" : " — " + details));

            eventPaymentComboBox.setVisible(true);
            eventPaymentComboBox.setManaged(true);
            eventPaymentfullORdown.setVisible(true);
            eventPaymentfullORdown.setManaged(true);

            customStage.close();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefHeight(40);
        cancelBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 8 20;");
        cancelBtn.setOnAction(e -> customStage.close());

        HBox btnRow = new HBox(10, confirmBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        VBox layout = new VBox(12, title, subtitle,
                nameLabel, nameField, guestsLabel, guestsField,
                detailsLabel, detailsArea, noteLabel, btnRow);
        layout.setStyle("-fx-padding: 24; -fx-background-color: #ffffff;");
        customStage.setScene(new Scene(layout, 460, 480));
        customStage.showAndWait();
    }

    // ── Food Custom Order Popup ──────────────────────────────────────
    @FXML
    private void handleCreateFoodOrder() {
        Stage orderStage = new Stage();
        orderStage.initModality(Modality.APPLICATION_MODAL);
        orderStage.setTitle("Create Your Order");
        orderStage.setResizable(false);

        List<CheckBox> dishBoxes    = new ArrayList<>();
        List<CheckBox> dessertBoxes = new ArrayList<>();
        List<CheckBox> drinkBoxes   = new ArrayList<>();

        Label totalLabel = new Label("Total: ₱0");
        totalLabel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");

        Runnable updateTotal = () -> {
            double total = 0;
            for (int i = 0; i < dishBoxes.size();    i++) if (dishBoxes.get(i).isSelected())    total += Double.parseDouble(DISHES[i][1]);
            for (int i = 0; i < dessertBoxes.size(); i++) if (dessertBoxes.get(i).isSelected()) total += Double.parseDouble(DESSERTS[i][1]);
            for (int i = 0; i < drinkBoxes.size();   i++) if (drinkBoxes.get(i).isSelected())   total += Double.parseDouble(DRINKS[i][1]);
            totalLabel.setText("Total: ₱" + (int) total);
        };

        VBox mainLayout = new VBox(20);
        mainLayout.setStyle("-fx-padding: 24; -fx-background-color: #f4f6fb;");
        Label title = new Label("Create Your Own Order");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        mainLayout.getChildren().add(title);
        mainLayout.getChildren().add(buildMenuSection("🍽 Dishes",   DISHES,   dishBoxes,    updateTotal));
        mainLayout.getChildren().add(buildMenuSection("🍮 Desserts", DESSERTS, dessertBoxes, updateTotal));
        mainLayout.getChildren().add(buildMenuSection("🥤 Drinks",   DRINKS,   drinkBoxes,   updateTotal));

        HBox totalRow = new HBox();
        totalRow.setAlignment(Pos.CENTER_RIGHT);
        totalRow.getChildren().add(totalLabel);
        mainLayout.getChildren().add(totalRow);

        Button confirmBtn = new Button("Confirm Order");
        confirmBtn.setPrefWidth(200); confirmBtn.setPrefHeight(44);
        confirmBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-size: 14px; -fx-font-weight: bold; -fx-background-radius: 10;");
        confirmBtn.setOnAction(e -> {
            List<String> selected = new ArrayList<>();
            double total = 0;
            for (int i = 0; i < dishBoxes.size();    i++) if (dishBoxes.get(i).isSelected())    { selected.add(DISHES[i][0]);    total += Double.parseDouble(DISHES[i][1]);    }
            for (int i = 0; i < dessertBoxes.size(); i++) if (dessertBoxes.get(i).isSelected()) { selected.add(DESSERTS[i][0]);  total += Double.parseDouble(DESSERTS[i][1]);  }
            for (int i = 0; i < drinkBoxes.size();   i++) if (drinkBoxes.get(i).isSelected())   { selected.add(DRINKS[i][0]);    total += Double.parseDouble(DRINKS[i][1]);    }

            if (selected.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("No Items"); alert.setHeaderText(null);
                alert.setContentText("Please select at least one item!");
                alert.showAndWait();
                return;
            }
            customOrderSummary   = String.join(", ", selected);
            selectedPackagePrice = total;
            selectedPackageNumber = 1;
            selectedPackageName  = "Custom Order";
            foodPackageField.setText(customOrderSummary + " — ₱" + (int) total);
            orderStage.close();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefWidth(200); cancelBtn.setPrefHeight(44);
        cancelBtn.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                "-fx-font-size: 14px; -fx-background-radius: 10;");
        cancelBtn.setOnAction(e -> orderStage.close());

        HBox btnRow = new HBox(10, confirmBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER);
        mainLayout.getChildren().add(btnRow);

        ScrollPane scroll = new ScrollPane(mainLayout);
        scroll.setFitToWidth(true);
        orderStage.setScene(new Scene(scroll, 480, 620));
        orderStage.showAndWait();
    }

    private VBox buildMenuSection(String title, String[][] items,
                                  List<CheckBox> checkBoxList, Runnable updateTotal) {
        VBox section = new VBox(8);
        section.setStyle("-fx-background-color: #ffffff; -fx-border-color: #e5e7eb;" +
                "-fx-border-width: 1; -fx-padding: 16;" +
                "-fx-border-radius: 10; -fx-background-radius: 10;");
        Label sectionTitle = new Label(title);
        sectionTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        section.getChildren().add(sectionTitle);
        for (String[] item : items) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            CheckBox cb = new CheckBox(item[0]);
            cb.setStyle("-fx-font-size: 13px;");
            HBox.setHgrow(cb, Priority.ALWAYS);
            cb.setOnAction(e -> updateTotal.run());
            Label price = new Label("₱" + item[1]);
            price.setStyle("-fx-font-size: 13px; -fx-text-fill: #4a6cf7;");
            row.getChildren().addAll(cb, price);
            checkBoxList.add(cb);
            section.getChildren().add(row);
        }
        return section;
    }

    // ── Add Reservation (dispatcher) ─────────────────────────────────
    @FXML
    private void handleAddReservation() {
        String type = typeComboBox.getValue();
        if (type == null || type.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please select a reservation type.");
            return;
        }
        if ("Event".equals(type)) {
            handleAddEventReservation();
        } else {
            handleAddFoodReservation();
        }
    }

    // ── Event Reservation ────────────────────────────────────────────
    private void handleAddEventReservation() {
        String name          = eventNameField.getText().trim();
        String contact       = eventContactField.getText().trim();
        LocalDate date       = eventDatePicker.getValue();
        String time          = eventTimeField.getText().trim();
        String guestsText    = eventGuestsField.getText().trim();
        String address       = eventAddressField.getText().trim();
        String paymentMethod = eventPaymentComboBox.getValue();
        String paymentType   = eventPaymentfullORdown.getValue();   // ← correct variable name
        String notes         = eventNotesField.getText().trim();

        // ── Validations first ────────────────────────────────────────
        if (name.isEmpty() || contact.isEmpty() || date == null ||
                time.isEmpty() || address.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please fill all required fields!");
            return;
        }
        if (date.isBefore(LocalDate.now())) {
            showAlert(Alert.AlertType.ERROR, "Invalid Date", "Date cannot be in the past!");
            return;
        }
        if (!TIME_PATTERN.matcher(time).matches()) {
            showAlert(Alert.AlertType.ERROR, "Invalid Time", "Time must be in h:mm AM/PM format.");
            return;
        }
        if (!contact.matches("^(\\+63|09)\\d{9}$")) {
            showAlert(Alert.AlertType.ERROR, "Invalid Contact",
                    "Contact number must start with 09 or +63\n(e.g. 09123456789 or +639123456789).");
            return;
        }
        if (selectedPackageNumber == 0) {
            showAlert(Alert.AlertType.ERROR, "No Package", "Please choose a package first.");
            return;
        }
        if (paymentMethod == null || paymentMethod.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please select a payment method.");
            return;
        }
        if (paymentType == null || paymentType.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please select Full or Down payment.");
            return;
        }

        // ── Guest count ───────────────────────────────────────────────
        int totalGuests = 0;
        if (!guestsText.isEmpty()) {
            try {
                totalGuests = Integer.parseInt(guestsText);
                if (totalGuests < 0) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Guests", "Total Guests cannot be negative.");
                    return;
                }
                if (selectedPackageMaxGuests > 0 && totalGuests > selectedPackageMaxGuests
                        && selectedPackageNumber != 99) {
                    Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
                    confirmAlert.setTitle("Guest Count Warning");
                    confirmAlert.setHeaderText(null);
                    confirmAlert.setContentText(
                            "⚠️ You have " + totalGuests + " guests but " +
                                    selectedPackageName + " only accommodates up to " +
                                    selectedPackageMaxGuests + " guests.\n\n" +
                                    "Consider upgrading to a higher package or creating a Custom Package.\n\n" +
                                    "Do you still want to proceed?");
                    if (confirmAlert.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
                }
            } catch (NumberFormatException e) {
                showAlert(Alert.AlertType.ERROR, "Invalid Guests", "Total Guests must be a number.");
                return;
            }
        }

        // ── Payment amount / balance ──────────────────────────────────
        double amountPaid = 0;
        double balance    = 0;

        if ("Down".equals(paymentType)) {
            String amountText = eventAmountPaidField.getText().trim();
            if (amountText.isEmpty()) {
                showAlert(Alert.AlertType.ERROR, "Error", "Please enter the amount paid.");
                return;
            }
            try {
                amountPaid = Double.parseDouble(amountText);
                if (amountPaid <= 0) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid must be greater than zero.");
                    return;
                }
                if (amountPaid > selectedPackagePrice) {
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid cannot exceed the package price.");
                    return;
                }
                balance = selectedPackagePrice - amountPaid;
            } catch (NumberFormatException e) {
                showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Please enter a valid number for amount paid.");
                return;
            }
        } else {
            // Full payment
            amountPaid = selectedPackagePrice;
            balance    = 0;
        }

        // ── Build dateTime string ─────────────────────────────────────
        String normalizedTime = time.toUpperCase()
                .replaceAll("(?i)(AM|PM)", " $1").replaceAll("\\s+", " ").trim();
        String dateTime = date.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + normalizedTime;

        // ── Save to DB ────────────────────────────────────────────────
        boolean success = reservationDAO.addReservation(
                name, contact, "Event", dateTime, selectedPackageNumber,
                totalGuests, address, paymentMethod, notes,
                selectedPackageName, selectedPackagePrice, "",
                paymentType, amountPaid, balance
        );

        if (success) {
            showAlert(Alert.AlertType.INFORMATION, "Success", "Event reservation added successfully!");
            handleClear();
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to save reservation.");
        }
    }

    // ── Food Reservation ─────────────────────────────────────────────
    private void handleAddFoodReservation() {
        String name          = foodNameField.getText().trim();
        String contact       = foodContactField.getText().trim();
        LocalDate date       = foodDatePicker.getValue();
        String time          = foodTimeField.getText().trim();
        String address       = foodAddressField.getText().trim();
        String paymentMethod = foodPaymentComboBox.getValue();
        String notes         = foodNotesField.getText().trim();

        if (name.isEmpty() || contact.isEmpty() || date == null ||
                time.isEmpty() || address.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please fill all required fields!");
            return;
        }
        if (date.isBefore(LocalDate.now())) {
            showAlert(Alert.AlertType.ERROR, "Invalid Date", "Date cannot be in the past!");
            return;
        }
        if (!TIME_PATTERN.matcher(time).matches()) {
            showAlert(Alert.AlertType.ERROR, "Invalid Time", "Time must be in h:mm AM/PM format.");
            return;
        }
        if (!contact.matches("^(\\+63|09)\\d{9}$")) {
            showAlert(Alert.AlertType.ERROR, "Invalid Contact",
                    "Contact number must start with 09 or +63\n(e.g. 09123456789 or +639123456789).");
            return;
        }
        if (customOrderSummary.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "No Order", "Please create your food order first.");
            return;
        }
        if (paymentMethod == null || paymentMethod.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please select a payment method.");
            return;
        }

        String normalizedTime = time.toUpperCase()
                .replaceAll("(?i)(AM|PM)", " $1").replaceAll("\\s+", " ").trim();
        String dateTime = date.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + normalizedTime;

        // Food reservations are always treated as fully paid
        boolean success = reservationDAO.addReservation(
                name, contact, "Food", dateTime, selectedPackageNumber,
                0, address, paymentMethod, notes,
                selectedPackageName, selectedPackagePrice, customOrderSummary,
                "Full", selectedPackagePrice, 0
        );

        if (success) {
            showAlert(Alert.AlertType.INFORMATION, "Success", "Food reservation added successfully!");
            handleClear();
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to save reservation.");
        }
    }

    // ── Clear / Reset ─────────────────────────────────────────────────
    @FXML
    private void handleClear() {
        typeComboBox.setValue(null);
        resetAll();
    }

    private void resetAll() {
        eventForm.setVisible(false); eventForm.setManaged(false);
        foodForm.setVisible(false);  foodForm.setManaged(false);

        eventNameField.clear();
        eventDatePicker.setValue(null);
        eventTimeField.clear();
        eventAddressField.clear();
        eventContactField.clear();
        eventGuestsField.clear();
        eventGuestsField.setStyle("-fx-font-size: 14px; -fx-background-radius: 10;" +
                "-fx-border-radius: 10; -fx-border-color: #e5e7eb; -fx-padding: 10;");
        eventPaymentComboBox.setValue(null);
        eventPaymentfullORdown.setValue(null);
        eventPaymentComboBox.setVisible(false);
        eventPaymentComboBox.setManaged(false);
        eventPaymentfullORdown.setVisible(false);
        eventPaymentfullORdown.setManaged(false);
        eventAmountPaidField.clear();
        eventAmountPaidField.setVisible(false);
        eventAmountPaidField.setManaged(false);
        eventAmountPaidField.setUserData(null);   // reset listener guard
        eventBalanceLabel.setText("");
        eventBalanceLabel.setVisible(false);
        eventBalanceLabel.setManaged(false);
        eventPackageField.clear();
        eventNotesField.clear();

        foodNameField.clear();
        foodDatePicker.setValue(null);
        foodTimeField.clear();
        foodAddressField.clear();
        foodContactField.clear();
        foodPaymentComboBox.setValue(null);
        foodPackageField.clear();
        foodNotesField.clear();

        selectedPackageNumber   = 0;
        selectedPackageName     = "";
        selectedPackagePrice    = 0;
        selectedPackageMaxGuests = 0;
        customOrderSummary      = "";
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}