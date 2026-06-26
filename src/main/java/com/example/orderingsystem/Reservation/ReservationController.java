package com.example.orderingsystem.Reservation;

import java.util.Map;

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
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javafx.scene.control.SpinnerValueFactory;


public class ReservationController {

    // Type selector
    @FXML
    private ComboBox<String> typeComboBox;

    // Event form fields
    @FXML
    private VBox eventForm;
    @FXML
    private TextField eventNameField;
    @FXML
    private DatePicker eventDatePicker;
    @FXML
    private TextField eventTimeField;
    @FXML
    private TextField eventAddressField;
    @FXML
    private TextField eventContactField;
    @FXML
    private TextField eventGuestsField;
    @FXML
    private ComboBox<String> eventPaymentComboBox;
    @FXML
    private ComboBox<String> eventPaymentfullORdown;
    @FXML
    private TextField eventAmountPaidField;
    @FXML
    private Label eventBalanceLabel;
    @FXML
    private TextField eventPackageField;
    @FXML
    private TextArea eventNotesField;

    // Food form fields
    @FXML
    private VBox foodForm;
    @FXML
    private TextField foodNameField;
    @FXML
    private DatePicker foodDatePicker;
    @FXML
    private TextField foodTimeField;
    @FXML
    private TextField foodAddressField;
    @FXML
    private TextField foodContactField;
    @FXML
    private ComboBox<String> foodPaymentComboBox;
    @FXML
    private ComboBox<String> foodPaymentfullORdown;
    @FXML
    private TextField foodAmountPaidField;
    @FXML
    private Label foodBalanceLabel;
    @FXML
    private TextField foodPackageField;
    @FXML
    private TextArea foodNotesField;

    // Food and Package Listing
    @FXML
    private VBox packagesListBox;
    @FXML
    private VBox foodMenuListBox;

    private final ReservationDAO reservationDAO = new ReservationDAO();
    private int selectedPackageNumber = 0;
    private String selectedPackageName = "";
    private double selectedPackagePrice = 0;
    private String customOrderSummary = "";
    private int selectedPackageMaxGuests = 0;

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^(1[0-2]|0?[1-9]):[0-5]\\d\\s?(AM|PM|am|pm)$");

    private final FoodReservationMenuDAO foodMenuDAO = new FoodReservationMenuDAO();

    // ── Initialize ───────────────────────────────────────────────────
    @FXML
    public void initialize() {
        typeComboBox.getItems().addAll("Event", "Food");
        eventPaymentComboBox.getItems().addAll("Cash", "GCash");
        eventPaymentfullORdown.getItems().addAll("Full", "Down");
        foodPaymentfullORdown.getItems().addAll("Full", "Down");
        foodPaymentComboBox.getItems().addAll("Cash", "GCash");
        populatePackagesList();
        populateFoodMenuList();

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
                } catch (NumberFormatException ignored) {
                }
            }
        });
    }

    private void populatePackagesList() {

        packagesListBox.getChildren().clear();


        List<PackageDAO.Package> livePackages = PackageDAO.getAllPackages();

        if (livePackages.isEmpty()) {
            Label emptyLabel = new Label("No event packages available.");
            emptyLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");
            packagesListBox.getChildren().add(emptyLabel);
            return;
        }

        for (PackageDAO.Package pkg : livePackages) {

            HBox row = new HBox(15);
            row.setAlignment(Pos.CENTER_LEFT);

            Label nameLabel = new Label(pkg.packageName + " — up to " + pkg.maxGuests + " guests");
            nameLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151;");


            HBox.setHgrow(nameLabel, Priority.ALWAYS);

            Label priceLabel = new Label("₱" + String.format("%,.2f", pkg.price));
            priceLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");


            priceLabel.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

            row.getChildren().addAll(nameLabel, priceLabel);
            packagesListBox.getChildren().add(row);
        }
    }

    private void populateFoodMenuList() {
        foodMenuListBox.getChildren().clear();

        Map<String, List<FoodReservationMenuDAO.MenuItem>> menuByCategory = foodMenuDAO.getMenuByCategory();

        if (menuByCategory.isEmpty()) {
            Label empty = new Label("No menu items found.");
            empty.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af;");
            foodMenuListBox.getChildren().add(empty);
            return;
        }

        for (Map.Entry<String, List<FoodReservationMenuDAO.MenuItem>> entry : menuByCategory.entrySet()) {
            Label sectionLabel = new Label(entry.getKey());
            sectionLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #6b7280; -fx-padding: 6 0 0 0;");
            foodMenuListBox.getChildren().add(sectionLabel);

            for (FoodReservationMenuDAO.MenuItem item : entry.getValue()) {
                HBox row = new HBox();
                row.setAlignment(Pos.CENTER_LEFT);

                Label nameLabel = new Label(item.name);
                nameLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151;");
                HBox.setHgrow(nameLabel, Priority.ALWAYS);

                Label priceLabel = new Label("₱" + String.format("%,.2f", item.price));
                priceLabel.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");

                row.getChildren().addAll(nameLabel, priceLabel);
                foodMenuListBox.getChildren().add(row);
            }
        }
    }

    private void setupDatePicker(DatePicker dp) {
        dp.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (date.isBefore(LocalDate.now())) {
                    setDisable(true);
                    setStyle("-fx-background-color: #eeeeee;");
                }
            }
        });
    }

    // ── Clock Popups ─────────────────────────────────────────────────
    @FXML
    private void handleOpenClock() {
        openClockPopup(eventTimeField);
    }

    @FXML
    private void handleOpenFoodClock() {
        openClockPopup(foodTimeField);
    }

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

        hourSpinner.setPrefWidth(80);
        hourSpinner.setPrefHeight(44);
        hourSpinner.setStyle("-fx-font-size: 16px;");
        hourSpinner.setEditable(true);
        minuteSpinner.setPrefWidth(80);
        minuteSpinner.setPrefHeight(44);
        minuteSpinner.setStyle("-fx-font-size: 16px;");
        minuteSpinner.setEditable(true);

        ToggleGroup amPmGroup = new ToggleGroup();
        ToggleButton amBtn = new ToggleButton("AM");
        ToggleButton pmBtn = new ToggleButton("PM");
        amBtn.setToggleGroup(amPmGroup);
        pmBtn.setToggleGroup(amPmGroup);
        amBtn.setSelected(true);
        amBtn.setPrefWidth(60);
        amBtn.setPrefHeight(44);
        pmBtn.setPrefWidth(60);
        pmBtn.setPrefHeight(44);
        amBtn.setStyle("-fx-font-size: 14px; -fx-background-radius: 8;");
        pmBtn.setStyle("-fx-font-size: 14px; -fx-background-radius: 8;");

        HBox amPmBox = new HBox(4, amBtn, pmBtn);
        amPmBox.setAlignment(Pos.CENTER);

        Label colonLabel = new Label(":");
        colonLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        HBox spinnerRow = new HBox(8, hourSpinner, colonLabel, minuteSpinner, amPmBox);
        spinnerRow.setAlignment(Pos.CENTER);

        Button confirmBtn = new Button("Set Time");
        confirmBtn.setPrefWidth(180);
        confirmBtn.setPrefHeight(44);
        confirmBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                "-fx-font-size: 14px; -fx-font-weight: bold; -fx-background-radius: 10;");
        confirmBtn.setOnAction(e -> {
            int hour = hourSpinner.getValue();
            int minute = minuteSpinner.getValue();
            String amPm = amBtn.isSelected() ? "AM" : "PM";
            targetField.setText(hour + ":" + String.format("%02d", minute) + " " + amPm);
            clockStage.close();
        });

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefWidth(180);
        cancelBtn.setPrefHeight(44);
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
            double paid = Double.parseDouble(eventAmountPaidField.getText().trim());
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

    @FXML
    private void handleFoodPaymentTypeChanged() {
        String selected = foodPaymentfullORdown.getValue();
        boolean isDown = "Down".equals(selected);

        foodAmountPaidField.setVisible(isDown);
        foodAmountPaidField.setManaged(isDown);
        foodBalanceLabel.setVisible(isDown);
        foodBalanceLabel.setManaged(isDown);

        if (isDown) {
            if (foodAmountPaidField.getUserData() == null) {
                foodAmountPaidField.setUserData("listenerAttached");
                foodAmountPaidField.textProperty().addListener(
                        (obs, oldVal, newVal) -> updateFoodBalanceLabel());
            }
            updateFoodBalanceLabel();
        } else {
            foodAmountPaidField.clear();
            foodBalanceLabel.setText("");
        }
    }

    private void updateFoodBalanceLabel() {
        try {
            double paid = Double.parseDouble(foodAmountPaidField.getText().trim());
            double balance = selectedPackagePrice - paid;
            if (balance < 0) {
                foodBalanceLabel.setText("⚠️ Amount paid exceeds order total!");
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

    // ── Event Package Popup ──────────────────────────────────────────
    @FXML
    private void handleChoosePackage() {
        Stage pkgStage = new Stage();
        pkgStage.initModality(Modality.APPLICATION_MODAL);
        pkgStage.setTitle("Choose a Live Package");

        VBox mainLayout = new VBox(16);
        mainLayout.setStyle("-fx-padding: 24; -fx-background-color: #f4f6fb;");

        Label title = new Label("Select a Package");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #111827;");
        mainLayout.getChildren().add(title);

        // Fetch live packages from your DAO
        List<PackageDAO.Package> livePackages = PackageDAO.getAllPackages();

        for (PackageDAO.Package pkg : livePackages) {
            VBox card = new VBox(8);
            card.setStyle("-fx-background-color: #ffffff;" +
                    "-fx-border-color: #e5e7eb; -fx-border-width: 1;" +
                    "-fx-padding: 16; -fx-border-radius: 10; -fx-background-radius: 10;");

            HBox headerRow = new HBox();
            headerRow.setAlignment(Pos.CENTER_LEFT);

            Label pkgName = new Label(pkg.packageName);
            pkgName.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");

            Label pkgPrice = new Label("₱" + String.format("%,.2f", pkg.price));
            pkgPrice.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");
            HBox.setHgrow(pkgName, Priority.ALWAYS);
            headerRow.getChildren().addAll(pkgName, pkgPrice);

            String dishesCountStr = (pkg.dishCount == null) ? "—" : String.valueOf(pkg.dishCount);
            Label dishesInfo = new Label("🍽 " + dishesCountStr + " dishes   👥 Up to " + pkg.maxGuests + " guests");
            dishesInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");

            Label inclusions = new Label(pkg.description == null ? "No details provided." : pkg.description);
            inclusions.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151;");
            inclusions.setWrapText(true);

            Button selectBtn = new Button("Select this Package");
            selectBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                    "-fx-font-size: 13px; -fx-font-weight: bold;" +
                    "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");

            selectBtn.setOnAction(e -> {
                // Track selection using live properties
                selectedPackageNumber = pkg.id;
                selectedPackageName = pkg.packageName;
                selectedPackagePrice = pkg.price;
                selectedPackageMaxGuests = pkg.maxGuests;

                eventGuestsField.setText(String.valueOf(pkg.maxGuests));
                eventGuestsField.setStyle("-fx-font-size: 14px; -fx-background-radius: 10;" +
                        "-fx-border-radius: 10; -fx-border-color: #e5e7eb; -fx-padding: 10;");

                eventPackageField.setText(pkg.packageName + " — ₱" +
                        String.format("%,.2f", selectedPackagePrice) +
                        " (Up to " + pkg.maxGuests + " guests)");

                eventPaymentComboBox.setVisible(true);
                eventPaymentComboBox.setManaged(true);
                eventPaymentfullORdown.setVisible(true);
                eventPaymentfullORdown.setManaged(true);

                if ("Down".equals(eventPaymentfullORdown.getValue())) updateBalanceLabel();
                pkgStage.close();
            });

            card.getChildren().addAll(headerRow, dishesInfo, inclusions, selectBtn);
            mainLayout.getChildren().add(card);
        }

        mainLayout.getChildren().add(new Separator());

        // Custom Package Card
        VBox customCard = new VBox(8);
        customCard.setStyle("-fx-background-color: #ffffff;" +
                "-fx-border-color: #000; -fx-border-width: 2;" +
                "-fx-padding: 16; -fx-border-radius: 10; -fx-background-radius: 10;");
        Label customTitle = new Label(" Custom Package");
        customTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #000;");
        Label customSubtitle = new Label("For groups exceeding 250 guests or special requirements");
        customSubtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");
        customSubtitle.setWrapText(true);
        Button customBtn = new Button("Create Custom Package");
        customBtn.setStyle("-fx-background-color: #000; -fx-text-fill: white;" +
                "-fx-font-size: 13px; -fx-font-weight: bold;" +
                "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;");
        customBtn.setOnAction(e -> {
            pkgStage.close();
            handleCreateCustomPackage();
        });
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

        Label title = new Label("Custom Package");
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
            String pkgName = nameField.getText().trim();
            String guests = guestsField.getText().trim();
            String details = detailsArea.getText().trim();
            if (pkgName.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Missing Info");
                alert.setHeaderText(null);
                alert.setContentText("Please enter a package name.");
                alert.showAndWait();
                return;
            }
            selectedPackageNumber = 99;
            selectedPackageName = pkgName;
            selectedPackagePrice = 0;
            selectedPackageMaxGuests = guests.isEmpty() ? 9999 : Integer.parseInt(guests);
            if (!guests.isEmpty()) eventGuestsField.setText(guests);
            eventPackageField.setText("✨ " + pkgName +
                    (guests.isEmpty() ? "" : " (" + guests + " guests)") +
                    (details.isEmpty() ? "" : " — " + details));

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
        // 1. Initialize your existing DAO and fetch the pre-grouped map
        FoodReservationMenuDAO menuDAO = new FoodReservationMenuDAO();
        Map<String, List<FoodReservationMenuDAO.MenuItem>> groupedMenu = menuDAO.getMenuByCategory();

        if (groupedMenu.isEmpty()) {
            Alert alert = new Alert(Alert.AlertType.WARNING, "No food items found in the database. Please add some in Menu Management first!");
            alert.show();
            return;
        }

        // Initialize the popup window stage
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Create Your Order");

        VBox mainContent = new VBox(20);
        mainContent.setPadding(new javafx.geometry.Insets(20));
        mainContent.setStyle("-fx-background-color: #f4f6fb;");

        ScrollPane scrollPane = new ScrollPane(mainContent);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefSize(460, 620);

        // Track which checkbox belongs to which MenuItem data entity
        Map<CheckBox, FoodReservationMenuDAO.MenuItem> checkBoxesMap = new HashMap<>();

        // Running total label setup
        Label liveTotalLabel = new Label("Total: ₱0.00");
        liveTotalLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        // Dynamic listener function to update totals whenever a user changes a selection
        Runnable updateLiveTotal = () -> {
            double currentTotal = 0.0;
            for (Map.Entry<CheckBox, FoodReservationMenuDAO.MenuItem> entry : checkBoxesMap.entrySet()) {
                if (entry.getKey().isSelected()) {
                    currentTotal += entry.getValue().price; // Accesses your public .price field
                }
            }
            liveTotalLabel.setText("Total: ₱" + String.format("%,.2f", currentTotal));
        };

        // 2. Loop through your existing pre-grouped database map
        for (Map.Entry<String, List<FoodReservationMenuDAO.MenuItem>> section : groupedMenu.entrySet()) {
            String categoryName = section.getKey();
            List<FoodReservationMenuDAO.MenuItem> itemsList = section.getValue();

            // White card wrapper for each category section
            VBox categoryCard = new VBox(12);
            categoryCard.setStyle("-fx-background-color: #ffffff; -fx-padding: 20; " +
                    "-fx-background-radius: 14; -fx-border-color: #e5e7eb; -fx-border-radius: 14;");

            // Format and show category title header (e.g., "🍽 DISHES")
            String cleanTitle = categoryName.substring(0, 1).toUpperCase() + categoryName.substring(1).toLowerCase();
            Label cardHeader = new Label("🍽 " + cleanTitle);
            cardHeader.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #111827;");
            categoryCard.getChildren().add(cardHeader);

            // Render every dish inside this category row-by-row
            for (FoodReservationMenuDAO.MenuItem item : itemsList) {
                HBox row = new HBox(10);
                row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

                CheckBox cb = new CheckBox(item.name); // Accesses your public .name field
                cb.setStyle("-fx-font-size: 13px; -fx-text-fill: #374151;");
                HBox.setHgrow(cb, Priority.ALWAYS);
                cb.setMaxWidth(Double.MAX_VALUE);

                // Re-calculate the preview total instantly on check/uncheck actions
                cb.setOnAction(e -> updateLiveTotal.run());

                Label priceLabel = new Label("₱" + String.format("%,.2f", item.price));
                priceLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #4a6cf7;");

                row.getChildren().addAll(cb, priceLabel);
                categoryCard.getChildren().add(row);

                checkBoxesMap.put(cb, item);
            }

            mainContent.getChildren().add(categoryCard);
        }

        // 3. Bottom Footer Control Layout Panel
        HBox footerRow = new HBox(15);
        footerRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        footerRow.setPadding(new javafx.geometry.Insets(10, 0, 0, 0));

        Button confirmBtn = new Button("Confirm Selection");
        HBox.setHgrow(confirmBtn, Priority.ALWAYS);
        confirmBtn.setMaxWidth(Double.MAX_VALUE);
        confirmBtn.setStyle("-fx-background-color: #4a6cf7; -fx-text-fill: white; -fx-font-weight: bold; " +
                "-fx-padding: 12; -fx-background-radius: 10; -fx-cursor: hand; -fx-font-size: 14px;");

        confirmBtn.setOnAction(e -> {
            StringBuilder summaryBuilder = new StringBuilder();
            double finalTotal = 0.0;

            for (Map.Entry<CheckBox, FoodReservationMenuDAO.MenuItem> entry : checkBoxesMap.entrySet()) {
                CheckBox cb = entry.getKey();
                if (cb.isSelected()) {
                    FoodReservationMenuDAO.MenuItem item = entry.getValue();
                    summaryBuilder.append("• ").append(item.name).append("\n");
                    finalTotal += item.price;
                }
            }

            // Commit outputs back onto your Reservation Form parent controllers properties
            this.customOrderSummary = summaryBuilder.toString().trim();
            this.selectedPackagePrice = finalTotal;
            this.selectedPackageName = "Custom Food Order";

            if (customOrderSummary.isEmpty()) {
                this.foodPackageField.setText("");
            } else {
                this.foodPackageField.setText("Custom Order (Total: ₱" + String.format("%,.2f", finalTotal) + ")");
            }

            // Handle down-payment real-time calculation field displays if currently selected
            if ("Down".equals(foodPaymentfullORdown.getValue())) {
                foodAmountPaidField.setText("");
                foodBalanceLabel.setText("Total Due: ₱" + String.format("%,.2f", finalTotal));
            }

            dialog.close();
        });

        footerRow.getChildren().addAll(liveTotalLabel, confirmBtn);
        mainContent.getChildren().add(footerRow);

        Scene scene = new Scene(scrollPane);
        dialog.setScene(scene);
        dialog.showAndWait();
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
        String name = eventNameField.getText().trim();
        String contact = eventContactField.getText().trim();
        LocalDate date = eventDatePicker.getValue();
        String time = eventTimeField.getText().trim();
        String guestsText = eventGuestsField.getText().trim();
        String address = eventAddressField.getText().trim();
        String paymentMethod = eventPaymentComboBox.getValue();
        String paymentType = eventPaymentfullORdown.getValue();   // ← correct variable name
        String notes = eventNotesField.getText().trim();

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
        double balance = 0;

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
            balance = 0;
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
        String name = foodNameField.getText().trim();
        String contact = foodContactField.getText().trim();
        LocalDate date = foodDatePicker.getValue();
        String time = foodTimeField.getText().trim();
        String address = foodAddressField.getText().trim();
        String paymentMethod = foodPaymentComboBox.getValue();
        String notes = foodNotesField.getText().trim();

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


        String paymentType = foodPaymentfullORdown.getValue();
        if (paymentType == null || paymentType.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Error", "Please select Full or Down payment.");
            return;
        }

        double amountPaid = 0;
        double balance = 0;

        if ("Down".equals(paymentType)) {
            String amountText = foodAmountPaidField.getText().trim();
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
                    showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Amount paid cannot exceed the order total.");
                    return;
                }
                balance = selectedPackagePrice - amountPaid;
            } catch (NumberFormatException e) {
                showAlert(Alert.AlertType.ERROR, "Invalid Amount", "Please enter a valid number for amount paid.");
                return;
            }
        } else {
            amountPaid = selectedPackagePrice;
            balance = 0;
        }

        String normalizedTime = time.toUpperCase()
                .replaceAll("(?i)(AM|PM)", " $1").replaceAll("\\s+", " ").trim();
        String dateTime = date.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + normalizedTime;

        boolean success = reservationDAO.addReservation(
                name, contact, "Food", dateTime, selectedPackageNumber,
                0, address, paymentMethod, notes,
                selectedPackageName, selectedPackagePrice, customOrderSummary,
                paymentType, amountPaid, balance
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
        eventForm.setVisible(false);
        eventForm.setManaged(false);
        foodForm.setVisible(false);
        foodForm.setManaged(false);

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
        foodPaymentfullORdown.setValue(null);
        foodAmountPaidField.clear();
        foodAmountPaidField.setVisible(false);
        foodAmountPaidField.setManaged(false);
        foodAmountPaidField.setUserData(null);
        foodBalanceLabel.setText("");
        foodBalanceLabel.setVisible(false);
        foodBalanceLabel.setManaged(false);

        selectedPackageNumber = 0;
        selectedPackageName = "";
        selectedPackagePrice = 0;
        selectedPackageMaxGuests = 0;
        customOrderSummary = "";
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}