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
            "g", "kg", "ml", "L", "tsp", "tbsp", "cup", "pcs", "slice",
            "pack", "sachet", "bottle", "can", "bunch", "loaf", "sheet", "oz", "lb"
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

        recipeTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) populateEditPanel(newVal);
        });

        if (editPanel != null) editPanel.setVisible(false);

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

    /**
     * Loads recipe from food_ingredients, but always resolves the CURRENT ingredient name
     * and unit from the inventory table via menu_ingredients → inventory join.
     * This ensures renames in inventory are immediately reflected here.
     */
    private void loadRecipe() {
        recipeList.clear();

        // Join food_ingredients with menu_ingredients and inventory to get live names/units
        String sql =
                "SELECT fi.id AS fi_id, " +
                        "       fi.food_id, " +
                        "       fi.quantity AS fi_quantity, " +
                        "       fi.price AS fi_price, " +
                        "       mi.id AS mi_id, " +
                        "       mi.inventory_id, " +
                        "       mi.quantity_required, " +
                        "       COALESCE(inv.ingredient_name, fi.name) AS resolved_name, " +
                        "       COALESCE(inv.unit, '') AS inventory_unit " +
                        "FROM food_ingredients fi " +
                        "LEFT JOIN menu_ingredients mi ON mi.food_id = fi.food_id " +
                        "    AND LOWER(mi.menu_item_name) = LOWER(fi.name) " +
                        "LEFT JOIN inventory inv ON inv.id = mi.inventory_id " +
                        "WHERE fi.food_id = ? " +
                        "ORDER BY fi.id";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentFood.getId());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int    fiId       = rs.getInt("fi_id");
                int    miId       = rs.getInt("mi_id");
                int    inventoryId = rs.getInt("inventory_id");
                String rawQty     = rs.getString("fi_quantity");
                double fiPrice    = rs.getDouble("fi_price");
                String resolvedName = rs.getString("resolved_name");
                String inventoryUnit = rs.getString("inventory_unit");

                // Parse qty number and unit from stored string (e.g. "2 ml")
                String qtyNum = rawQty == null ? "" : rawQty;
                String unit   = inventoryUnit; // prefer inventory's unit

                if (rawQty != null && !rawQty.isBlank() && !rawQty.equals("-")) {
                    String[] parts = rawQty.trim().split("(?<=\\d)(?=\\s*[a-zA-Z])", 2);
                    if (parts.length == 2) {
                        qtyNum = parts[0].trim();
                        // Only use parsed unit if inventory unit is blank
                        if (unit == null || unit.isBlank()) {
                            unit = parts[1].trim();
                        }
                    } else {
                        qtyNum = rawQty.trim();
                    }
                }

                // If the food_ingredients name differs from inventory name (due to rename),
                // sync food_ingredients.name to the current inventory name
                String storedName = rawQty != null ? rs.getString("resolved_name") : "";
                if (inventoryId > 0 && resolvedName != null) {
                    syncFoodIngredientName(fiId, resolvedName);
                }

                recipeList.add(new RecipeRow(
                        fiId,
                        resolvedName != null ? resolvedName : (rawQty != null ? rawQty : ""),
                        qtyNum,
                        unit != null ? unit : "",
                        fiPrice,
                        miId,
                        inventoryId
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        recalculateCost();
        clearEditPanel();
    }

    /**
     * Keeps food_ingredients.name in sync with the current inventory ingredient_name.
     * Called during loadRecipe() whenever we detect a name difference.
     */
    private void syncFoodIngredientName(int fiId, String currentInventoryName) {
        String sql = "UPDATE food_ingredients SET name = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentInventoryName);
            ps.setInt(2, fiId);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void populateEditPanel(RecipeRow row) {
        editingRow = row;
        editPanelTitle.setText("Editing: " + row.getName());
        editNameField.setText(row.getName());
        editNameField.setEditable(false); // Name comes from inventory — read-only
        editNameField.setStyle("-fx-font-size: 13px; -fx-background-radius: 7; " +
                "-fx-border-color: #d1d5db; -fx-border-radius: 7; -fx-padding: 6 10; " +
                "-fx-background-color: #f3f4f6; -fx-text-fill: #6b7280;");
        editQtyField.setText(row.getQuantity());

        // Set unit from the row (which came from inventory)
        String unit = row.getUnit();
        if (unit != null && !unit.isBlank()) {
            editUnitCombo.setValue(unit);
        } else {
            editUnitCombo.setValue(null);
        }
        editPriceField.setText(DF.format(row.getPrice()));
        editPanel.setVisible(true);
    }

    private void clearEditPanel() {
        editingRow = null;
        if (editPanel    != null) editPanel.setVisible(false);
        if (editNameField  != null) {
            editNameField.clear();
            editNameField.setEditable(false);
        }
        if (editQtyField   != null) editQtyField.clear();
        if (editUnitCombo  != null) editUnitCombo.setValue(null);
        if (editPriceField != null) editPriceField.clear();
        recipeTable.getSelectionModel().clearSelection();
    }

    @FXML
    private void handleSaveEdit() {
        if (editingRow == null) return;

        String newQty   = editQtyField.getText().trim();
        String newUnit  = editUnitCombo.getValue() != null ? editUnitCombo.getValue().trim() : "";
        String newPrice = editPriceField.getText().trim();

        if (newQty.isEmpty()) { showError("Quantity cannot be empty."); return; }

        double qty, price;
        try { qty = Double.parseDouble(newQty); }
        catch (NumberFormatException ex) { showError("Quantity must be a valid number."); return; }
        try { price = Double.parseDouble(newPrice); }
        catch (NumberFormatException ex) { showError("Cost must be a valid number."); return; }

        // Validate unit matches inventory unit
        if (editingRow.getInventoryId() > 0) {
            String inventoryUnit = getInventoryUnit(editingRow.getInventoryId());
            if (inventoryUnit != null && !inventoryUnit.isBlank() &&
                    !inventoryUnit.equalsIgnoreCase(newUnit)) {
                Alert warn = new Alert(Alert.AlertType.WARNING);
                warn.setTitle("Unit Mismatch");
                warn.setHeaderText("Unit mismatch with inventory");
                warn.setContentText("The inventory stores this ingredient in \"" + inventoryUnit +
                        "\" but you entered \"" + newUnit + "\". " +
                        "Using inventory unit \"" + inventoryUnit + "\" for deduction accuracy.");
                warn.showAndWait();
                newUnit = inventoryUnit;
                editUnitCombo.setValue(newUnit);
            }
        }

        String qtyForStorage = qty + (newUnit.isBlank() ? "" : " " + newUnit);

        // 1. Update food_ingredients (recipe costing display)
        IngredientDAO.updateIngredient(editingRow.getId(), editingRow.getName(), qtyForStorage, price);

        // 2. Update menu_ingredients quantity_required by inventory_id (most reliable key)
        if (editingRow.getMiId() > 0) {
            updateMenuIngredientQtyById(editingRow.getMiId(), qty);
        } else if (editingRow.getInventoryId() > 0) {
            // Fallback: match by food_id + inventory_id
            updateMenuIngredientQtyByInventoryId(currentFood.getId(), editingRow.getInventoryId(), qty);
        }

        loadRecipe();
    }

    /**
     * Updates menu_ingredients.quantity_required directly by primary key.
     * This is the most reliable approach — no name matching needed.
     */
    private void updateMenuIngredientQtyById(int miId, double newQty) {
        String sql = "UPDATE menu_ingredients SET quantity_required = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, newQty);
            ps.setInt(2, miId);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Fallback: update menu_ingredients by food_id + inventory_id composite.
     */
    private void updateMenuIngredientQtyByInventoryId(int foodId, int inventoryId, double newQty) {
        String sql = "UPDATE menu_ingredients SET quantity_required = ? WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, newQty);
            ps.setInt(2, foodId);
            ps.setInt(3, inventoryId);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Gets the unit stored in inventory for a given inventory id.
     */
    private String getInventoryUnit(int inventoryId) {
        String sql = "SELECT unit FROM inventory WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, inventoryId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("unit");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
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
        final FilteredList<Ingredient> filtered     = new FilteredList<>(masterList, p -> true);
        final String[] selectedCategory = {"All"};

        Label title = new Label("Select an Ingredient from Inventory");
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #111827;");

        Label searchLbl = new Label("Search:");
        searchLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        TextField searchField = new TextField();
        searchField.setPromptText("Type ingredient name...");
        searchField.setPrefHeight(36);
        searchField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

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

        Label listLbl = new Label("Available Ingredients:");
        listLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        ListView<Ingredient> listView = new ListView<>(filtered);
        listView.setPrefHeight(200);
        listView.setStyle("-fx-background-radius: 8; -fx-border-color: #e5e7eb; -fx-border-radius: 8;");
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Ingredient item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null); setStyle("");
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

        Label selectedLabel = new Label("No ingredient selected");
        selectedLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280; -fx-font-style: italic;");

        Separator sep = new Separator();

        Label qtyLbl = new Label("Quantity Used per Serving:");
        qtyLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        TextField qtyField = new TextField();
        qtyField.setPromptText("e.g. 200");
        qtyField.setPrefHeight(36);
        qtyField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

        // Unit label — shows inventory's unit (read-only, locked to inventory)
        Label unitLbl = new Label("Unit (from inventory):");
        unitLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        Label unitDisplay = new Label("— select an ingredient first —");
        unitDisplay.setStyle("-fx-font-size: 13px; -fx-text-fill: #4a6cf7; -fx-font-weight: bold; " +
                "-fx-background-color: #eff6ff; -fx-background-radius: 8; -fx-padding: 8 12;");

        // Hidden combo that still holds the value for submission
        final String[] selectedUnit = {""};

        Label priceLbl = new Label("Cost Price for This Recipe (₱):");
        priceLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        TextField priceField = new TextField();
        priceField.setPromptText("e.g. 25.00");
        priceField.setPrefHeight(36);
        priceField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

        Label unitInfoLbl = new Label("ℹ Unit is locked to inventory to ensure accurate stock deduction.");
        unitInfoLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: #9ca3af; -fx-font-style: italic;");

        final int[] selectedInventoryId = {-1};

        listView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                selectedInventoryId[0] = newVal.getId();
                selectedLabel.setText("Selected: " + newVal.getName() +
                        "  (Stock: " + String.format("%.2f", newVal.getQuantity()) + " " + newVal.getUnit() + ")");
                selectedLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #16a34a; -fx-font-weight: bold;");

                // Lock unit to inventory unit
                String inventoryUnit = newVal.getUnit() != null ? newVal.getUnit() : "";
                selectedUnit[0] = inventoryUnit;
                unitDisplay.setText(inventoryUnit.isBlank() ? "(no unit)" : inventoryUnit);

                if (priceField.getText().isBlank()) {
                    priceField.setText(DF.format(newVal.getPrice()));
                }
            }
        });

        Label errorLabel = new Label("");
        errorLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");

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
            String unitText  = selectedUnit[0]; // always from inventory
            String priceText = priceField.getText().trim();

            if (qtyText.isEmpty())   { errorLabel.setText("Please enter the quantity used."); return; }
            if (priceText.isEmpty()) { errorLabel.setText("Please enter the cost price.");    return; }

            double qty, price;
            try { qty   = Double.parseDouble(qtyText);   }
            catch (NumberFormatException ex) { errorLabel.setText("Quantity must be a valid number."); return; }
            try { price = Double.parseDouble(priceText); }
            catch (NumberFormatException ex) { errorLabel.setText("Price must be a valid number.");    return; }

            // Check for duplicate ingredient in this food's recipe
            if (recipeAlreadyHasIngredient(currentFood.getId(), selected.getId())) {
                errorLabel.setText("This ingredient is already in the recipe. Edit the existing row instead.");
                return;
            }

            String qtyForStorage = qty + (unitText.isBlank() ? "" : " " + unitText);

            // Save to food_ingredients (recipe costing display + cost calc)
            // Store ingredient name as the CURRENT inventory name (linked by inventory_id)
            IngredientDAO.addIngredient(currentFood.getId(), selected.getName(), qtyForStorage, price);

            // Save/update to menu_ingredients (actual inventory deduction on order complete)
            // Uses inventory_id as the reliable foreign key — not name
            ensureMenuIngredientLink(currentFood.getId(), selected.getName(), selected.getId(), qty);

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
                searchLbl, searchField,
                catLbl, catPane,
                listLbl, listView,
                selectedLabel,
                sep,
                qtyLbl, qtyField,
                unitLbl, unitDisplay,
                unitInfoLbl,
                priceLbl, priceField,
                errorLabel,
                btnRow
        );

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #ffffff; -fx-border-color: transparent;");

        dialog.setScene(new Scene(scroll, 520, 660));
        dialog.showAndWait();
    }

    /**
     * Checks if this food already has an ingredient linked to the given inventory id.
     */
    private boolean recipeAlreadyHasIngredient(int foodId, int inventoryId) {
        String sql = "SELECT 1 FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, foodId);
            ps.setInt(2, inventoryId);
            ResultSet rs = ps.executeQuery();
            return rs.next();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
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
        confirm.setContentText("This removes it from recipe costing and unlinks it from inventory deduction.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                IngredientDAO.deleteIngredient(row.getId());
                // Also remove the menu_ingredients link so deduction stops
                if (row.getMiId() > 0) {
                    deleteMenuIngredientById(row.getMiId());
                } else if (row.getInventoryId() > 0) {
                    deleteMenuIngredientByFoodAndInventory(currentFood.getId(), row.getInventoryId());
                }
                loadRecipe();
            }
        });
    }

    private void deleteMenuIngredientById(int miId) {
        String sql = "DELETE FROM menu_ingredients WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, miId);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void deleteMenuIngredientByFoodAndInventory(int foodId, int inventoryId) {
        String sql = "DELETE FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, foodId);
            ps.setInt(2, inventoryId);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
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

    /**
     * Inserts a menu_ingredients row if one doesn't already exist for this food+inventory pair.
     * If it does exist, updates the quantity_required and menu_item_name to keep in sync.
     * Uses inventory_id as the primary key for matching — never name.
     */
    private void ensureMenuIngredientLink(int foodId, String ingredientName, int inventoryId, double quantityRequired) {
        String checkSql  = "SELECT id FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        String insertSql = "INSERT INTO menu_ingredients (food_id, menu_item_name, inventory_id, quantity_required) VALUES (?, ?, ?, ?)";
        String updateSql = "UPDATE menu_ingredients SET quantity_required = ?, menu_item_name = ? WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setInt(1, foodId);
                check.setInt(2, inventoryId);
                ResultSet rs = check.executeQuery();
                if (rs.next()) {
                    // Already exists — update quantity and sync name
                    try (PreparedStatement upd = conn.prepareStatement(updateSql)) {
                        upd.setDouble(1, quantityRequired);
                        upd.setString(2, ingredientName);
                        upd.setInt(3, foodId);
                        upd.setInt(4, inventoryId);
                        upd.executeUpdate();
                    }
                    return;
                }
            }
            try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                insert.setInt(1, foodId);
                insert.setString(2, ingredientName);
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

    /**
     * RecipeRow now carries miId and inventoryId for reliable DB operations.
     */
    public static class RecipeRow {
        private final int    id;           // food_ingredients.id
        private final String name;
        private final String quantity;
        private final String unit;
        private final double price;
        private final int    miId;         // menu_ingredients.id (0 if not linked)
        private final int    inventoryId;  // inventory.id (0 if not linked)

        public RecipeRow(int id, String name, String quantity, String unit,
                         double price, int miId, int inventoryId) {
            this.id          = id;
            this.name        = name;
            this.quantity    = quantity;
            this.unit        = unit;
            this.price       = price;
            this.miId        = miId;
            this.inventoryId = inventoryId;
        }

        public int    getId()          { return id; }
        public String getName()        { return name; }
        public String getQuantity()    { return quantity; }
        public String getUnit()        { return unit; }
        public double getPrice()       { return price; }
        public int    getMiId()        { return miId; }
        public int    getInventoryId() { return inventoryId; }
    }
}