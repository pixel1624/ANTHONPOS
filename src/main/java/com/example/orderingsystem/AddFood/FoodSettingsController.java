package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Inventory.Ingredient;
import com.example.orderingsystem.Inventory.InventoryDAO;
import com.example.orderingsystem.Inventory.UnitConverter;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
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

        recipeTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> {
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

        foodNameLabel.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.setOnKeyPressed(e -> {
                    if (e.getCode() == KeyCode.ESCAPE) closeStage();
                });
            }
        });
    }

    // ── Close ─────────────────────────────────────────────────────────────────

    @FXML
    private void handleClose() { closeStage(); }

    private void closeStage() {
        Stage stage = (Stage) foodNameLabel.getScene().getWindow();
        if (stage != null) stage.close();
    }

    // ── Recipe loading ────────────────────────────────────────────────────────

    private void loadRecipe() {
        recipeList.clear();

        // Pull inventory price + price_quantity so we can auto-calculate ingredient cost
        // Cost = (inv_price / inv_price_qty) * recipe_qty_in_base_unit
        String sql =
                "SELECT fi.id AS fi_id, " +
                        "       fi.food_id, " +
                        "       fi.quantity AS fi_quantity, " +
                        "       mi.id AS mi_id, " +
                        "       mi.inventory_id, " +
                        "       mi.quantity_required, " +
                        "       COALESCE(inv.ingredient_name, fi.name) AS resolved_name, " +
                        "       COALESCE(inv.unit, '') AS inventory_unit, " +
                        "       COALESCE(inv.price, 0) AS inv_price, " +
                        "       COALESCE(inv.price_quantity, 1) AS inv_price_qty " +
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
                int    fiId          = rs.getInt("fi_id");
                int    miId          = rs.getInt("mi_id");
                int    inventoryId   = rs.getInt("inventory_id");
                String rawQty        = rs.getString("fi_quantity");
                String resolvedName  = rs.getString("resolved_name");
                String inventoryUnit = rs.getString("inventory_unit");
                double invPrice      = rs.getDouble("inv_price");
                double invPriceQty   = rs.getDouble("inv_price_qty");
                if (invPriceQty <= 0) invPriceQty = 1.0;

                String qtyNum = rawQty == null ? "" : rawQty;
                String unit   = inventoryUnit;

                // Parse display quantity and unit from fi_quantity (e.g. "200 g")
                if (rawQty != null && !rawQty.isBlank() && !rawQty.equals("-")) {
                    String[] parts = rawQty.trim().split("(?<=\\d)(?=\\s*[a-zA-Z])", 2);
                    if (parts.length == 2) {
                        qtyNum = parts[0].trim();
                        if (unit == null || unit.isBlank()) unit = parts[1].trim();
                    } else {
                        qtyNum = rawQty.trim();
                    }
                }

                // Auto-calculate cost from inventory price ratio:
                // (invPrice / invPriceQty) * quantity_required_in_base_unit
                // quantity_required (from menu_ingredients) is already in base unit
                double computedPrice = 0.0;
                double quantityRequired = rs.getDouble("quantity_required");
                if (invPriceQty > 0 && quantityRequired > 0) {
                    // Use the base unit quantity stored in menu_ingredients for accurate costing
                    computedPrice = (invPrice / invPriceQty) * quantityRequired;
                } else {
                    // Fallback: parse display qty if menu_ingredients link not available
                    try {
                        double recipeQty = Double.parseDouble(qtyNum);
                        computedPrice = (invPrice / invPriceQty) * recipeQty;
                    } catch (NumberFormatException ignored) {}
                }

                if (inventoryId > 0 && resolvedName != null) {
                    syncFoodIngredientName(fiId, resolvedName);
                }

                recipeList.add(new RecipeRow(
                        fiId,
                        resolvedName != null ? resolvedName : (rawQty != null ? rawQty : ""),
                        qtyNum,
                        unit != null ? unit : "",
                        computedPrice,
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

    // ── Edit panel ────────────────────────────────────────────────────────────

    private void populateEditPanel(RecipeRow row) {
        editingRow = row;
        editPanelTitle.setText("Editing: " + row.getName());
        editNameField.setText(row.getName());
        editNameField.setEditable(false);
        editNameField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 7; " +
                        "-fx-border-color: #d1d5db; -fx-border-radius: 7; -fx-padding: 6 10; " +
                        "-fx-background-color: #f3f4f6; -fx-text-fill: #6b7280;");
        editQtyField.setText(row.getQuantity());

        String unit = row.getUnit();
        if (unit != null && !unit.isBlank()) editUnitCombo.setValue(unit);
        else editUnitCombo.setValue(null);

        // Price is auto-computed from inventory — show it read-only
        if (editPriceField != null) {
            editPriceField.setText(DF.format(row.getPrice()));
            editPriceField.setEditable(false);
            editPriceField.setStyle(
                    "-fx-font-size: 13px; -fx-background-radius: 7; " +
                            "-fx-border-color: #d1d5db; -fx-border-radius: 7; -fx-padding: 6 10; " +
                            "-fx-background-color: #f3f4f6; -fx-text-fill: #6b7280;");
        }
        editPanel.setVisible(true);
    }

    private void clearEditPanel() {
        editingRow = null;
        if (editPanel      != null) editPanel.setVisible(false);
        if (editNameField  != null) { editNameField.clear(); editNameField.setEditable(false); }
        if (editQtyField   != null) editQtyField.clear();
        if (editUnitCombo  != null) editUnitCombo.setValue(null);
        if (editPriceField != null) editPriceField.clear();
        recipeTable.getSelectionModel().clearSelection();
    }

    // ── handleSaveEdit — price is auto-computed from inventory ratio ──────────

    @FXML
    private void handleSaveEdit() {
        if (editingRow == null) return;

        String newQty  = editQtyField.getText().trim();
        String newUnit = editUnitCombo.getValue() != null
                ? editUnitCombo.getValue().trim() : "";

        if (newQty.isEmpty()) { showError("Quantity cannot be empty."); return; }

        double qty;
        try { qty = Double.parseDouble(newQty); }
        catch (NumberFormatException ex) { showError("Quantity must be a valid number."); return; }

        // Convert to inventory base unit before writing to menu_ingredients
        double qtyInBase = qty;
        if (editingRow.getInventoryId() > 0) {
            String inventoryUnit = getInventoryUnit(editingRow.getInventoryId());
            if (inventoryUnit != null && !inventoryUnit.isBlank()) {
                if (!UnitConverter.isCompatible(newUnit, inventoryUnit)) {
                    Alert warn = new Alert(Alert.AlertType.WARNING);
                    warn.setTitle("Unit Mismatch");
                    warn.setHeaderText("Incompatible unit with inventory");
                    warn.setContentText(
                            "\"" + newUnit + "\" cannot be converted to \"" + inventoryUnit +
                                    "\" (e.g. mixing weight and volume). " +
                                    "Please pick a compatible unit.");
                    warn.showAndWait();
                    return;
                }
                qtyInBase = UnitConverter.toInventoryBase(qty, newUnit, inventoryUnit);
            }
        }

        // food_ingredients stores the display value + chosen unit (human-readable recipe)
        // Price stored as 0.0 — it is derived live from inventory on load
        String qtyForStorage = qty + (newUnit.isBlank() ? "" : " " + newUnit);
        IngredientDAO.updateIngredient(editingRow.getId(), editingRow.getName(), qtyForStorage, 0.0);

        // menu_ingredients stores BASE unit quantity (used for stock deduction + cost calc)
        if (editingRow.getMiId() > 0) {
            updateMenuIngredientQtyById(editingRow.getMiId(), qtyInBase);
        } else if (editingRow.getInventoryId() > 0) {
            updateMenuIngredientQtyByInventoryId(
                    currentFood.getId(), editingRow.getInventoryId(), qtyInBase);
        }

        loadRecipe();
    }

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

    private void updateMenuIngredientQtyByInventoryId(int foodId, int inventoryId, double newQty) {
        String sql =
                "UPDATE menu_ingredients SET quantity_required = ? " +
                        "WHERE food_id = ? AND inventory_id = ?";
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
    private void handleCancelEdit() { clearEditPanel(); }

    // ── Ingredient picker ─────────────────────────────────────────────────────

    @FXML
    private void handleOpenIngredientPicker() { showIngredientPickerDialog(); }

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
                if (cat != null && !cat.isBlank() && !categories.contains(cat))
                    categories.add(cat);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        final ObservableList<Ingredient> masterList =
                FXCollections.observableArrayList(allIngredients);
        final FilteredList<Ingredient> filtered =
                new FilteredList<>(masterList, p -> true);
        final String[] selectedCategory = {"All"};

        // ── UI labels/fields ──────────────────────────────────────────────────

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
                catButtons.forEach(b ->
                        b.setStyle(b.getText().equals(cat) ? activeStyle : idleStyle));
                applyFilter(filtered, searchField.getText(), cat);
            });
        }

        searchField.textProperty().addListener((obs, o, n) ->
                applyFilter(filtered, n, selectedCategory[0]));

        Label listLbl = new Label("Available Ingredients:");
        listLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");

        ListView<Ingredient> listView = new ListView<>(filtered);
        listView.setPrefHeight(200);
        listView.setStyle(
                "-fx-background-radius: 8; -fx-border-color: #e5e7eb; -fx-border-radius: 8;");
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Ingredient item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null); setStyle("");
                } else {
                    String cat = (item.getCategory() == null || item.getCategory().isBlank())
                            ? "Uncategorized" : item.getCategory();
                    double pq = item.getPriceQuantity() <= 0 ? 1.0 : item.getPriceQuantity();
                    setText(item.getName() + "   [" + cat + "]   Stock: " +
                            UnitConverter.format(item.getQuantity(), item.getUnit()) +
                            "   ₱" + String.format("%.2f", item.getPrice()) +
                            " per " + UnitConverter.formatNum(pq) + " " + item.getUnit());
                    setStyle("-fx-font-size: 12px;");
                }
            }
        });

        Label selectedLabel = new Label("No ingredient selected");
        selectedLabel.setStyle(
                "-fx-font-size: 12px; -fx-text-fill: #6b7280; -fx-font-style: italic;");

        Separator sep = new Separator();

        Label qtyLbl = new Label("Quantity Used per Serving:");
        qtyLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        TextField qtyField = new TextField();
        qtyField.setPromptText("e.g. 200");
        qtyField.setPrefHeight(36);
        qtyField.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 8;" +
                        "-fx-border-color: #e5e7eb; -fx-border-radius: 8; -fx-padding: 6 12;");

        // Unit: free ComboBox — user may choose any unit compatible with inventory
        Label unitLbl = new Label("Unit:");
        unitLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        ComboBox<String> unitCombo = new ComboBox<>(FXCollections.observableArrayList(UNITS));
        unitCombo.setEditable(true);
        unitCombo.setPromptText("select or type...");
        unitCombo.setPrefWidth(Double.MAX_VALUE);
        unitCombo.setStyle("-fx-font-size: 13px; -fx-background-radius: 8;");

        // Conversion hint shown live below the unit picker
        Label unitHintLbl = new Label();
        unitHintLbl.setStyle(
                "-fx-font-size: 10px; -fx-text-fill: #6b7280; -fx-font-style: italic;");

        // Tracks the inventory base unit for the selected ingredient
        final String[] inventoryBaseUnit = {""};

        Runnable updateHint = () -> {
            String du  = unitCombo.getValue();
            String ibu = inventoryBaseUnit[0];
            if (du == null || du.isBlank() || ibu.isBlank()) {
                unitHintLbl.setText("");
                return;
            }
            if (!UnitConverter.isCompatible(du, ibu)) {
                unitHintLbl.setText(
                        "⚠ \"" + du + "\" cannot convert to \"" + ibu +
                                "\" — pick a compatible unit.");
                unitHintLbl.setStyle(
                        "-fx-font-size: 10px; -fx-text-fill: #e53935; -fx-font-style: italic;");
                return;
            }
            if (du.equalsIgnoreCase(ibu)) {
                unitHintLbl.setText("✓ Same as inventory unit — no conversion needed.");
                unitHintLbl.setStyle(
                        "-fx-font-size: 10px; -fx-text-fill: #16a34a; -fx-font-style: italic;");
                return;
            }
            try {
                double qty       = Double.parseDouble(qtyField.getText().trim());
                double converted = UnitConverter.toInventoryBase(qty, du, ibu);
                unitHintLbl.setText(String.format(
                        "→ %.4g %s will be stored as %.4g %s in inventory",
                        qty, du, converted, ibu));
                unitHintLbl.setStyle(
                        "-fx-font-size: 10px; -fx-text-fill: #1976d2; -fx-font-style: italic;");
            } catch (NumberFormatException e) {
                unitHintLbl.setText("→ enter a quantity above to see conversion");
                unitHintLbl.setStyle(
                        "-fx-font-size: 10px; -fx-text-fill: #6b7280; -fx-font-style: italic;");
            }
        };

        unitCombo.valueProperty().addListener((obs, o, n) -> updateHint.run());
        qtyField.textProperty().addListener((obs, o, n)   -> updateHint.run());

        final int[] selectedInvId = {-1};
        // Holds price/priceQty of the selected inventory ingredient for live cost preview
        final double[] selectedPriceRatio = {0.0, 1.0};

        // Auto-computed cost preview (read-only) — updates as user types qty
        Label costPreviewLbl = new Label("Estimated cost per serving:");
        costPreviewLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #374151;");
        Label costPreviewValue = new Label("Select an ingredient first");
        costPreviewValue.setStyle("-fx-font-size: 13px; -fx-text-fill: #1976d2; -fx-font-weight: bold;");

        Runnable updateCostPreview = () -> {
            try {
                double qty         = Double.parseDouble(qtyField.getText().trim());
                String unitText    = unitCombo.getValue() != null ? unitCombo.getValue() : "";
                String ibu         = inventoryBaseUnit[0];
                // Convert display qty to base unit for cost calc
                double qtyInBase   = (ibu.isBlank() || unitText.isBlank())
                        ? qty : UnitConverter.toInventoryBase(qty, unitText, ibu);
                double invPrice    = selectedPriceRatio[0];
                double invPriceQty = selectedPriceRatio[1] <= 0 ? 1.0 : selectedPriceRatio[1];
                // Cost = (price / price_quantity) * qty_in_base
                double cost        = (invPrice / invPriceQty) * qtyInBase;
                costPreviewValue.setText(String.format("₱%.2f  (₱%.4f per %s × %.4g %s)",
                        cost, invPrice / invPriceQty,
                        ibu.isBlank() ? unitText : ibu,
                        qtyInBase,
                        ibu.isBlank() ? unitText : ibu));
            } catch (NumberFormatException e) {
                costPreviewValue.setText("Enter a quantity above to preview cost");
            }
        };

        // When an ingredient is selected, pre-fill unit and load its price ratio
        listView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                selectedInvId[0] = newVal.getId();
                selectedLabel.setText("Selected: " + newVal.getName() +
                        "  (Stock: " + UnitConverter.format(newVal.getQuantity(), newVal.getUnit()) + ")");
                selectedLabel.setStyle(
                        "-fx-font-size: 12px; -fx-text-fill: #16a34a; -fx-font-weight: bold;");
                String invUnit = newVal.getUnit() != null ? newVal.getUnit() : "";
                inventoryBaseUnit[0] = invUnit;
                unitCombo.setValue(invUnit);
                // Load price ratio from inventory
                selectedPriceRatio[0] = newVal.getPrice();
                selectedPriceRatio[1] = newVal.getPriceQuantity();
                double pq = selectedPriceRatio[1] <= 0 ? 1.0 : selectedPriceRatio[1];
                costPreviewValue.setText(String.format(
                        "₱%.4f per %s  (₱%.2f per %.4g %s)",
                        newVal.getPrice() / pq, invUnit,
                        newVal.getPrice(), pq, invUnit));
                updateHint.run();
                updateCostPreview.run();
            }
        });

        qtyField.textProperty().addListener((obs, o, n) -> updateCostPreview.run());
        unitCombo.valueProperty().addListener((obs, o, n) -> updateCostPreview.run());

        Label errorLabel = new Label("");
        errorLabel.setStyle(
                "-fx-font-size: 12px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");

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

        // ── Add logic: validate, convert, save ───────────────────────────────
        Runnable doAdd = () -> {
            Ingredient selected = listView.getSelectionModel().getSelectedItem();
            if (selected == null) {
                errorLabel.setText("Please select an ingredient from the list.");
                return;
            }
            String qtyText  = qtyField.getText().trim();
            String unitText = unitCombo.getValue() != null ? unitCombo.getValue().trim() : "";

            if (qtyText.isEmpty())  { errorLabel.setText("Please enter the quantity used."); return; }
            if (unitText.isEmpty()) { errorLabel.setText("Please select a unit.");           return; }

            double qty;
            try { qty = Double.parseDouble(qtyText); }
            catch (NumberFormatException ex) {
                errorLabel.setText("Quantity must be a valid number."); return;
            }

            // Validate unit is compatible with inventory base unit
            String ibu = inventoryBaseUnit[0];
            if (!ibu.isBlank() && !UnitConverter.isCompatible(unitText, ibu)) {
                errorLabel.setText(
                        "\"" + unitText + "\" is incompatible with inventory unit \"" + ibu + "\".");
                return;
            }

            if (recipeAlreadyHasIngredient(currentFood.getId(), selected.getId())) {
                errorLabel.setText(
                        "This ingredient is already in the recipe. Edit the existing row instead.");
                return;
            }

            // food_ingredients: display value + chosen unit (human-readable in recipe table)
            // Price is stored as 0.0 — derived live from inventory on load
            String qtyForStorage = qty + (unitText.isBlank() ? "" : " " + unitText);
            IngredientDAO.addIngredient(
                    currentFood.getId(), selected.getName(), qtyForStorage, 0.0);

            // menu_ingredients: BASE unit quantity for accurate stock deduction + cost calculation
            double qtyInBase = ibu.isBlank()
                    ? qty
                    : UnitConverter.toInventoryBase(qty, unitText, ibu);
            ensureMenuIngredientLink(
                    currentFood.getId(), selected.getName(), selected.getId(), qtyInBase);

            loadRecipe();
            dialog.close();
        };

        addBtn.setOnAction(e -> doAdd.run());
        qtyField.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) doAdd.run(); });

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
                unitLbl, unitCombo,
                unitHintLbl,
                costPreviewLbl, costPreviewValue,
                errorLabel,
                btnRow
        );

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #ffffff; -fx-border-color: transparent;");

        Scene scene = new Scene(scroll, 520, 680);
        scene.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) dialog.close(); });

        dialog.setScene(scene);
        dialog.showAndWait();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean recipeAlreadyHasIngredient(int foodId, int inventoryId) {
        String sql = "SELECT 1 FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, foodId);
            ps.setInt(2, inventoryId);
            return ps.executeQuery().next();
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
        confirm.setContentText(
                "This removes it from recipe costing and unlinks it from inventory deduction.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                IngredientDAO.deleteIngredient(row.getId());
                if (row.getMiId() > 0) {
                    deleteMenuIngredientById(row.getMiId());
                } else if (row.getInventoryId() > 0) {
                    deleteMenuIngredientByFoodAndInventory(
                            currentFood.getId(), row.getInventoryId());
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
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void deleteMenuIngredientByFoodAndInventory(int foodId, int inventoryId) {
        String sql = "DELETE FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, foodId);
            ps.setInt(2, inventoryId);
            ps.executeUpdate();
        } catch (Exception e) { e.printStackTrace(); }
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

    private void ensureMenuIngredientLink(
            int foodId, String ingredientName, int inventoryId, double quantityRequired) {
        String checkSql  = "SELECT id FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        String insertSql =
                "INSERT INTO menu_ingredients " +
                        "(food_id, menu_item_name, inventory_id, quantity_required) " +
                        "VALUES (?, ?, ?, ?)";
        String updateSql =
                "UPDATE menu_ingredients SET quantity_required = ?, menu_item_name = ? " +
                        "WHERE food_id = ? AND inventory_id = ?";
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setInt(1, foodId);
                check.setInt(2, inventoryId);
                ResultSet rs = check.executeQuery();
                if (rs.next()) {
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
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void showError(String msg) { new Alert(Alert.AlertType.ERROR, msg).show(); }

    private Button makeBtn(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle(
                "-fx-background-color: " + color + "; -fx-text-fill: white;" +
                        "-fx-font-size: 11px; -fx-cursor: hand;" +
                        "-fx-background-radius: 5; -fx-padding: 4 10;");
        return btn;
    }

    // ── RecipeRow ─────────────────────────────────────────────────────────────

    public static class RecipeRow {
        private final int    id;
        private final String name;
        private final String quantity;
        private final String unit;
        private final double price;
        private final int    miId;
        private final int    inventoryId;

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