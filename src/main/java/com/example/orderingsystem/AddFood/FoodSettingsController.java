package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Inventory.Ingredient;
import com.example.orderingsystem.Inventory.InventoryDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.*;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class FoodSettingsController {

    @FXML private Label foodNameLabel;
    @FXML private TableView<RecipeRow>           recipeTable;
    @FXML private TableColumn<RecipeRow, String> rcNameCol;
    @FXML private TableColumn<RecipeRow, String> rcQtyCol;
    @FXML private TableColumn<RecipeRow, String> rcUnitCol;
    @FXML private TableColumn<RecipeRow, Double> rcPriceCol;
    @FXML private TableColumn<RecipeRow, Void>   rcActionCol;
    @FXML private Label     ingredientCostLabel;
    @FXML private Label     foodCostPctLabel;
    @FXML private TextField sellingPriceField;

    // Edit panel controls (injected from FXML)
    @FXML private VBox      editPanel;
    @FXML private Label     editPanelTitle;
    @FXML private TextField editNameField;
    @FXML private TextField editQtyField;
    @FXML private ComboBox<String> editUnitCombo;
    @FXML private TextField editPriceField;

    private MenuItem currentFood;
    private FoodPageController parentController;
    private static final DecimalFormat DF = new DecimalFormat("0.00");
    private final ObservableList<RecipeRow> recipeList = FXCollections.observableArrayList();

    private RecipeRow editingRow = null;

    private static final List<String> UNITS = List.of(
            "g", "kg", "ml", "L", "tsp", "tbsp", "cup", "pcs", "slice", "pack", "sachet", "bottle", "can", "bunch", "loaf", "sheet", "oz", "lb"
    );

    @FXML
    public void initialize() {
        rcNameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        rcQtyCol.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        rcUnitCol.setCellValueFactory(new PropertyValueFactory<>("unit"));
        rcPriceCol.setCellValueFactory(new PropertyValueFactory<>("price"));

        rcPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : "₱ " + DF.format(v));
            }
        });

        rcActionCol.setCellFactory(col -> new TableCell<>() {
            private final Button del = makeBtn("Remove", "#ef4444");
            {
                del.setOnAction(e -> {
                    RecipeRow row = getTableView().getItems().get(getIndex());
                    deleteRecipeRow(row);
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                setGraphic(empty ? null : del);
            }
        });

        recipeTable.setItems(recipeList);

        // Row click → populate edit panel
        recipeTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                populateEditPanel(newVal);
            }
        });

        // Hide edit panel initially
        if (editPanel != null) editPanel.setVisible(false);

        // Setup edit unit combo
        if (editUnitCombo != null) {
            editUnitCombo.setItems(FXCollections.observableArrayList(UNITS));
            editUnitCombo.setEditable(true);
        }
    }

    public void setFood(MenuItem food, FoodPageController parent) {
        this.currentFood      = food;
        this.parentController = parent;
        foodNameLabel.setText(food.getName());
        sellingPriceField.setText(DF.format(food.getSellingPrice()));
        loadRecipe();
    }

    private void loadRecipe() {
        recipeList.clear();
        String sql = "SELECT id, name, quantity, price FROM food_ingredients WHERE food_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentFood.getId());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String rawQty = rs.getString("quantity");
                String qtyNum = rawQty == null ? "" : rawQty;
                String unit   = "";
                if (rawQty != null && !rawQty.isBlank() && !rawQty.equals("-")) {
                    String[] parts = rawQty.trim().split("(?<=\\d)(?=\\s*[a-zA-Z])", 2);
                    if (parts.length == 2) {
                        qtyNum = parts[0].trim();
                        unit   = parts[1].trim();
                    }
                }
                recipeList.add(new RecipeRow(
                        rs.getInt("id"),
                        rs.getString("name"),
                        qtyNum,
                        unit,
                        rs.getDouble("price")
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        recalculateCost();
        clearEditPanel();
    }

    private void populateEditPanel(RecipeRow row) {
        editingRow = row;
        editPanelTitle.setText("Editing: " + row.getName());
        editNameField.setText(row.getName());
        editQtyField.setText(row.getQuantity());

        String unit = row.getUnit();
        if (unit != null && !unit.isBlank() && UNITS.contains(unit)) {
            editUnitCombo.setValue(unit);
        } else {
            editUnitCombo.setValue(unit);
        }
        editPriceField.setText(DF.format(row.getPrice()));
        editPanel.setVisible(true);
    }

    private void clearEditPanel() {
        editingRow = null;
        if (editPanel != null) editPanel.setVisible(false);
        if (editNameField  != null) editNameField.clear();
        if (editQtyField   != null) editQtyField.clear();
        if (editUnitCombo  != null) editUnitCombo.setValue(null);
        if (editPriceField != null) editPriceField.clear();
        recipeTable.getSelectionModel().clearSelection();
    }

    @FXML
    private void handleSaveEdit() {
        if (editingRow == null) return;

        String newName  = editNameField.getText().trim();
        String newQty   = editQtyField.getText().trim();
        String newUnit  = editUnitCombo.getValue() != null ? editUnitCombo.getValue().trim() : "";
        String newPrice = editPriceField.getText().trim();

        if (newName.isEmpty()) {
            showError("Ingredient name cannot be empty.");
            return;
        }
        if (newQty.isEmpty()) {
            showError("Quantity cannot be empty.");
            return;
        }

        double price;
        try {
            price = Double.parseDouble(newPrice);
        } catch (NumberFormatException ex) {
            showError("Cost must be a valid number.");
            return;
        }

        double qty;
        try {
            qty = Double.parseDouble(newQty);
        } catch (NumberFormatException ex) {
            showError("Quantity must be a valid number.");
            return;
        }

        String qtyForStorage = qty + (newUnit.isBlank() ? "" : " " + newUnit);
        IngredientDAO.updateIngredient(editingRow.getId(), newName, qtyForStorage, price);
        loadRecipe();
    }

    @FXML
    private void handleCancelEdit() {
        clearEditPanel();
    }

    @FXML
    private void handleOpenIngredientPicker() {
        showIngredientPickerDialog();
    }

    private void showIngredientPickerDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Add Ingredient from Inventory");
        dialog.setResizable(false);

        List<Ingredient> allIngredients = new ArrayList<>();
        List<String> categories = new ArrayList<>();
        categories.add("All");

        try {
            InventoryDAO dao = new InventoryDAO();
            allIngredients = dao.getAllIngredients();
            for (Ingredient ing : allIngredients) {
                String cat = ing.getCategory();
                if (cat != null && !cat.isBlank() && !categories.contains(cat)) {
                    categories.add(cat);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        final ObservableList<Ingredient> masterList = FXCollections.observableArrayList(allIngredients);
        final FilteredList<Ingredient> filtered = new FilteredList<>(masterList, p -> true);
        final String[] selectedCategory = {"All"};

        // ── Title
        Label title = new Label("Select an Ingredient from Inventory");
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        // ── Search
        Label searchLbl = new Label("Search:");
        searchLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        TextField searchField = new TextField();
        searchField.setPromptText("Type ingredient name...");
        searchField.setPrefHeight(36);
        searchField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

        // ── Category label + buttons
        Label catLbl = new Label("Filter by Category:");
        catLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        String activeStyle =
                "-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                        "-fx-font-size: 12px; -fx-font-weight: bold;" +
                        "-fx-background-radius: 20; -fx-cursor: hand; -fx-padding: 5 14;";
        String idleStyle =
                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                        "-fx-font-size: 12px; -fx-font-weight: bold;" +
                        "-fx-background-radius: 20; -fx-cursor: hand; -fx-padding: 5 14;";

        FlowPane catPane = new FlowPane();
        catPane.setHgap(8);
        catPane.setVgap(8);

        List<Button> catButtons = new ArrayList<>();
        for (String cat : categories) {
            Button btn = new Button(cat);
            btn.setStyle(cat.equals("All") ? activeStyle : idleStyle);
            catButtons.add(btn);
            catPane.getChildren().add(btn);
            btn.setOnAction(e -> {
                selectedCategory[0] = cat;
                catButtons.forEach(b -> b.setStyle(b.getText().equals(cat) ? activeStyle : idleStyle));
                applyFilter(filtered, searchField.getText(), cat);
            });
        }

        searchField.textProperty().addListener((obs, o, n) ->
                applyFilter(filtered, n, selectedCategory[0]));

        // ── Ingredient list
        Label listLbl = new Label("Available Ingredients:");
        listLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        ListView<Ingredient> listView = new ListView<>(filtered);
        listView.setPrefHeight(200);
        listView.setStyle("-fx-background-radius: 8; -fx-border-color: #e5e7eb; -fx-border-radius: 8;");
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Ingredient item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    String cat = (item.getCategory() == null || item.getCategory().isBlank())
                            ? "Uncategorized" : item.getCategory();
                    setText(item.getName() + "   [" + cat + "]   Stock: " +
                            String.format("%.2f", item.getQuantity()) + " " + item.getUnit() +
                            "   ₱" + String.format("%.2f", item.getPrice()));
                    setStyle("-fx-font-size: 12px;");
                }
            }
        });

        // ── Selected info
        Label selectedLabel = new Label("No ingredient selected");
        selectedLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280; -fx-font-style: italic;");

        Separator sep = new Separator();

        // ── Qty
        Label qtyLbl = new Label("Quantity Used per Serving:");
        qtyLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        TextField qtyField = new TextField();
        qtyField.setPromptText("e.g. 200");
        qtyField.setPrefHeight(36);
        qtyField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

        // ── Unit — now a ComboBox
        Label unitLbl = new Label("Unit:");
        unitLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        ComboBox<String> unitCombo = new ComboBox<>(FXCollections.observableArrayList(UNITS));
        unitCombo.setEditable(true);
        unitCombo.setPromptText("Select or type unit...");
        unitCombo.setPrefHeight(36);
        unitCombo.setMaxWidth(Double.MAX_VALUE);
        unitCombo.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8;");

        // ── Price
        Label priceLbl = new Label("Cost Price for This Recipe (₱):");
        priceLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        TextField priceField = new TextField();
        priceField.setPromptText("e.g. 25.00");
        priceField.setPrefHeight(36);
        priceField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

        // Auto-fill on selection
        listView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                selectedLabel.setText("Selected: " + newVal.getName() +
                        "  (Stock: " + String.format("%.2f", newVal.getQuantity()) + " " + newVal.getUnit() + ")");
                selectedLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #16a34a; -fx-font-weight: bold;");

                // Auto-select unit from inventory
                String inventoryUnit = newVal.getUnit();
                if (inventoryUnit != null && !inventoryUnit.isBlank()) {
                    unitCombo.setValue(inventoryUnit);
                } else {
                    unitCombo.setValue(null);
                }

                if (priceField.getText().isBlank()) {
                    priceField.setText(DF.format(newVal.getPrice()));
                }
            }
        });

        Label errorLabel = new Label("");
        errorLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");

        // ── Buttons
        Button addBtn = new Button("+ Add to Recipe");
        addBtn.setPrefHeight(40);
        addBtn.setStyle(
                "-fx-background-color: #4a6cf7; -fx-text-fill: white;" +
                        "-fx-font-size: 13px; -fx-font-weight: bold;" +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 20;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefHeight(40);
        cancelBtn.setStyle(
                "-fx-background-color: #f3f4f6; -fx-text-fill: #374151;" +
                        "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-width: 1;" +
                        "-fx-border-radius: 8; -fx-cursor: hand; -fx-padding: 8 20;");
        cancelBtn.setOnAction(e -> dialog.close());

        addBtn.setOnAction(e -> {
            Ingredient selected = listView.getSelectionModel().getSelectedItem();
            if (selected == null) {
                errorLabel.setText("Please select an ingredient from the list.");
                return;
            }
            String qtyText   = qtyField.getText().trim();
            String unitText  = unitCombo.getValue() != null ? unitCombo.getValue().trim() : "";
            String priceText = priceField.getText().trim();

            if (qtyText.isEmpty()) {
                errorLabel.setText("Please enter the quantity used.");
                return;
            }
            if (priceText.isEmpty()) {
                errorLabel.setText("Please enter the cost price.");
                return;
            }

            double qty, price;
            try {
                qty = Double.parseDouble(qtyText);
            } catch (NumberFormatException ex) {
                errorLabel.setText("Quantity must be a valid number.");
                return;
            }
            try {
                price = Double.parseDouble(priceText);
            } catch (NumberFormatException ex) {
                errorLabel.setText("Price must be a valid number.");
                return;
            }

            String unit = unitText.isBlank() ? selected.getUnit() : unitText;
            String qtyForStorage = qty + (unit.isBlank() ? "" : " " + unit);

            IngredientDAO.addIngredient(currentFood.getId(), selected.getName(), qtyForStorage, price);
            ensureMenuIngredientLink(currentFood.getId(), currentFood.getName(), selected.getId(), qty);

            loadRecipe();
            dialog.close();
        });

        HBox btnRow = new HBox(10, addBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        VBox content = new VBox(10);
        content.setPadding(new Insets(20));
        content.setStyle("-fx-background-color: #ffffff;");
        content.getChildren().addAll(
                title,
                searchLbl,
                searchField,
                catLbl,
                catPane,
                listLbl,
                listView,
                selectedLabel,
                sep,
                qtyLbl,
                qtyField,
                unitLbl,
                unitCombo,
                priceLbl,
                priceField,
                errorLabel,
                btnRow
        );

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #ffffff; -fx-border-color: transparent;");

        dialog.setScene(new Scene(scroll, 520, 680));
        dialog.showAndWait();
    }

    private void applyFilter(FilteredList<Ingredient> filtered, String search, String category) {
        filtered.setPredicate(ing -> {
            boolean matchSearch = search == null || search.isBlank() ||
                    ing.getName().toLowerCase().contains(search.toLowerCase());
            boolean matchCat = "All".equals(category) ||
                    (ing.getCategory() != null && ing.getCategory().equals(category));
            return matchSearch && matchCat;
        });
    }

    private void deleteRecipeRow(RecipeRow row) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Remove Ingredient");
        confirm.setHeaderText("Remove \"" + row.getName() + "\" from recipe?");
        confirm.setContentText("This removes it from recipe costing. Inventory link is kept.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                IngredientDAO.deleteIngredient(row.getId());
                loadRecipe();
            }
        });
    }

    private void recalculateCost() {
        double total = recipeList.stream().mapToDouble(RecipeRow::getPrice).sum();
        ingredientCostLabel.setText("PHP " + DF.format(total));
        FoodDAO.updateIngredientCost(currentFood.getId(), total);
        currentFood.setIngredientCost(total);

        try {
            double sp = Double.parseDouble(sellingPriceField.getText().trim());
            if (sp > 0) {
                double pct = (total / sp) * 100;
                foodCostPctLabel.setText(DF.format(pct) + "% food cost");
            } else {
                foodCostPctLabel.setText("--");
            }
        } catch (NumberFormatException ex) {
            foodCostPctLabel.setText("--");
        }
    }

    @FXML
    private void handleSaveSellingPrice() {
        try {
            double sp = Double.parseDouble(sellingPriceField.getText().trim());
            FoodDAO.updateSellingPrice(currentFood.getId(), sp);
            currentFood.setSellingPrice(sp);
            recalculateCost();
            new Alert(Alert.AlertType.INFORMATION, "Selling price saved successfully!").show();
        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Invalid selling price.").show();
        }
    }

    private void ensureMenuIngredientLink(int foodId, String foodName, int inventoryId, double quantityRequired) {
        String checkSql  = "SELECT id FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        String insertSql = "INSERT INTO menu_ingredients (food_id, menu_item_name, inventory_id, quantity_required) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setInt(1, foodId);
                check.setInt(2, inventoryId);
                ResultSet rs = check.executeQuery();
                if (rs.next()) return;
            }
            try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                insert.setInt(1, foodId);
                insert.setString(2, foodName);
                insert.setInt(3, inventoryId);
                insert.setDouble(4, quantityRequired);
                insert.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showError(String msg) {
        new Alert(Alert.AlertType.ERROR, msg).show();
    }

    private Button makeBtn(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle(
                "-fx-background-color: " + color + "; -fx-text-fill: white;" +
                        "-fx-font-size: 11px; -fx-cursor: hand;" +
                        "-fx-background-radius: 5; -fx-padding: 4 10;");
        return btn;
    }

    public static class RecipeRow {
        private final int    id;
        private final String name;
        private final String quantity;
        private final String unit;
        private final double price;

        public RecipeRow(int id, String name, String quantity, String unit, double price) {
            this.id       = id;
            this.name     = name;
            this.quantity = quantity;
            this.unit     = unit;
            this.price    = price;
        }

        public int    getId()       { return id; }
        public String getName()     { return name; }
        public String getQuantity() { return quantity; }
        public String getUnit()     { return unit; }
        public double getPrice()    { return price; }
    }
}