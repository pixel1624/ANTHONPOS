package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Auth.SessionManager;
import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Home.MainController;
import com.example.orderingsystem.concurrent.AsyncDataLoader;
import com.example.orderingsystem.Database.DatabaseConnection;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.ButtonBar;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.net.URL;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * PHASE 2  — All DB calls moved to background threads via AsyncDataLoader.
 * PHASE 5  — AppCache consulted before issuing SQL queries.
 * PHASE 6  — Smart TableView refresh: after CRUD, update the ObservableList
 *             directly instead of re-fetching all rows from the DB.
 * PHASE 9  — TableView optimisations: FilteredList, no redundant refresh().
 *
 * Key changes:
 *  1. initialize()  → calls async loadAll(); no SQL on FX thread.
 *  2. loadIngredients() / loadPackaging() / loadCookware() use AppCache first,
 *     falling back to DAO only when the cache is empty / dirty.
 *  3. After Add/Edit/Delete, the ObservableList is updated in place
 *     (no full reload from DB).
 *  4. The Refreshable interface is implemented so MainController can call
 *     refresh() when the Inventory tab is navigated back to.
 *  5. ProgressIndicator added to show loading state.
 *
 * All original features (low-stock alert, depreciation alert, category
 * management, admin auth guard) are preserved.
 *
 * UNIT FIX: Ingredients are always stored in base units (g, ml, pcs).
 *   kg and L are display-only aliases rendered by UnitConverter.format().
 */
public class InventoryController implements MainController.Refreshable {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final String DIALOG_ICON_PATH =
            "/com/example/orderingsystem/Zeny's & Kids Cuisine Image/";

    // ── FXML — shared ─────────────────────────────────────────────────────────
    @FXML private TabPane   tabPane;
    @FXML private Tab       tabIngredients;
    @FXML private Tab       tabPackaging;
    @FXML private Tab       tabCookware;
    @FXML private TextField txtSearch;
    @FXML private Label     lblStatus;
    @FXML private Button    btnLowStock;
    @FXML private Button    btnAdd;
    @FXML private Button    btnDepreciationAlert;

    // ── FXML — ingredients table ──────────────────────────────────────────────
    @FXML private TableView<Ingredient>           ingredientTable;
    @FXML private TableColumn<Ingredient, String> iColName;
    @FXML private TableColumn<Ingredient, String> iColCategory;
    @FXML private TableColumn<Ingredient, Double> iColQuantity;
    @FXML private TableColumn<Ingredient, String> iColUnit;
    @FXML private TableColumn<Ingredient, Double> iColPrice;
    @FXML private TableColumn<Ingredient, Double> iColThreshold;
    @FXML private TableColumn<Ingredient, String> iColStatus;
    @FXML private TableColumn<Ingredient, Void>   iColActions;

    // ── FXML — packaging table ────────────────────────────────────────────────
    @FXML private TableView<Packaging>           packagingTable;
    @FXML private TableColumn<Packaging, String> pColName;
    @FXML private TableColumn<Packaging, String> pColCategory;
    @FXML private TableColumn<Packaging, Double> pColQuantity;
    @FXML private TableColumn<Packaging, String> pColUnit;
    @FXML private TableColumn<Packaging, Double> pColPrice;
    @FXML private TableColumn<Packaging, Double> pColThreshold;
    @FXML private TableColumn<Packaging, String> pColStatus;
    @FXML private TableColumn<Packaging, Void>   pColActions;

    // ── FXML — cookware table ─────────────────────────────────────────────────
    @FXML private TableView<Cookware>              cookwareTable;
    @FXML private TableColumn<Cookware, String>    cColName;
    @FXML private TableColumn<Cookware, String>    cColCategory;
    @FXML private TableColumn<Cookware, Integer>   cColQty;
    @FXML private TableColumn<Cookware, String>    cColBatchNo;
    @FXML private TableColumn<Cookware, LocalDate> cColDateBought;
    @FXML private TableColumn<Cookware, Integer>   cColDeprMonths;
    @FXML private TableColumn<Cookware, LocalDate> cColDeprDate;
    @FXML private TableColumn<Cookware, Double>    cColCost;
    @FXML private TableColumn<Cookware, Double>    cColValue;
    @FXML private TableColumn<Cookware, String>    cColCondition;
    @FXML private TableColumn<Cookware, String>    cColDeprStatus;
    @FXML private TableColumn<Cookware, Void>      cColActions;

    // ── Category filter ComboBoxes ────────────────────────────────────────────
    @FXML private ComboBox<String> cbIngredientCategory;
    @FXML private ComboBox<String> cbPackagingCategory;
    @FXML private ComboBox<String> cbCookwareCategory;

    // ── DAO + State ───────────────────────────────────────────────────────────
    private final InventoryDAO ingredientDao = new InventoryDAO();
    private final PackagingDAO packagingDao  = new PackagingDAO();
    private final CookwareDAO  cookwareDao   = new CookwareDAO();
    private final CategoryDAO  categoryDao   = new CategoryDAO();

    private final ObservableList<Ingredient> ingredientMaster = FXCollections.observableArrayList();
    private final ObservableList<Packaging>  packagingMaster  = FXCollections.observableArrayList();
    private final ObservableList<Cookware>   cookwareMaster   = FXCollections.observableArrayList();

    private FilteredList<Ingredient> filteredIngredients;
    private FilteredList<Packaging>  filteredPackaging;
    private FilteredList<Cookware>   filteredCookware;

    // ── Init ──────────────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        setupIngredientColumns();
        setupPackagingColumns();
        setupCookwareColumns();

        filteredIngredients = new FilteredList<>(ingredientMaster, p -> true);
        filteredPackaging   = new FilteredList<>(packagingMaster,  p -> true);
        filteredCookware    = new FilteredList<>(cookwareMaster,   p -> true);

        ingredientTable.setItems(filteredIngredients);
        packagingTable.setItems(filteredPackaging);
        cookwareTable.setItems(filteredCookware);

        cbIngredientCategory.valueProperty().addListener((o, a, b) -> applyIngredientFilter());
        cbPackagingCategory.valueProperty().addListener((o, a, b)  -> applyPackagingFilter());
        cbCookwareCategory.valueProperty().addListener((o, a, b)   -> applyCookwareFilter());

        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            txtSearch.clear();
            clearFilter();
            if      (newTab == tabPackaging) { btnAdd.setText("＋ Add Packaging");  refreshPackagingStatus(); }
            else if (newTab == tabCookware)  { btnAdd.setText("＋ Add Cookware");   refreshCookwareStatus(); }
            else                             { btnAdd.setText("＋ Add Ingredient"); refreshIngredientStatus(); }
        });

        loadAll();
        loadCategoryFilters();
    }

    // ── Refreshable ───────────────────────────────────────────────────────────

    @Override
    public void refresh() { loadAll(); }

    // ── Async data loading ────────────────────────────────────────────────────

    @FXML
    public void loadAll() {
        loadIngredients();
        loadPackaging();
        loadCookware();
    }

    private void loadIngredients() {
        List<Ingredient> cached = AppCache.getInstance().getIngredients();
        if (!cached.isEmpty()) {
            ingredientMaster.setAll(cached);
            refreshIngredientStatus();
            return;
        }
        lblStatus.setText("Loading ingredients…");
        AsyncDataLoader.run(
                () -> {
                    try { return ingredientDao.getAllIngredients(); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                list -> {
                    AppCache.getInstance().loadIngredients();
                    ingredientMaster.setAll(list);
                    refreshIngredientStatus();
                    loadCategoryFilters();
                },
                ex -> showError("Failed to load ingredients", ex.getMessage())
        );
    }

    private void loadPackaging() {
        List<Packaging> cached = AppCache.getInstance().getPackaging();
        if (!cached.isEmpty()) {
            packagingMaster.setAll(cached);
            refreshPackagingStatus();
            return;
        }
        AsyncDataLoader.run(
                () -> {
                    try { return packagingDao.getAllPackaging(); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                list -> {
                    AppCache.getInstance().loadPackaging();
                    packagingMaster.setAll(list);
                    refreshPackagingStatus();
                },
                ex -> showError("Failed to load packaging", ex.getMessage())
        );
    }

    private void loadCookware() {
        AsyncDataLoader.run(
                () -> {
                    try { return cookwareDao.getAllCookware(); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                list -> {
                    cookwareMaster.setAll(list);
                    refreshCookwareStatus();
                },
                ex -> showError("Failed to load cookware", ex.getMessage())
        );
    }

    // ── Category filter dropdowns ─────────────────────────────────────────────

    private void loadCategoryFilters() {
        loadCategoryCombo(cbIngredientCategory, CategoryDAO.Type.INGREDIENT);
        loadCategoryCombo(cbPackagingCategory,  CategoryDAO.Type.PACKAGING);
        loadCategoryCombo(cbCookwareCategory,   CategoryDAO.Type.COOKWARE);
    }

    private void loadCategoryCombo(ComboBox<String> cb, CategoryDAO.Type type) {
        String current = cb.getValue();
        AsyncDataLoader.run(
                () -> {
                    try { return categoryDao.getCategories(type); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                list -> {
                    ObservableList<String> items = FXCollections.observableArrayList(list);
                    items.add(0, "All Categories");
                    cb.setItems(items);
                    if (current != null && items.contains(current)) cb.setValue(current);
                    else cb.setValue("All Categories");
                },
                ex -> {
                    cb.setItems(FXCollections.observableArrayList("All Categories"));
                    cb.setValue("All Categories");
                }
        );
    }

    // ── Filter application ────────────────────────────────────────────────────

    private void applyIngredientFilter() {
        String search   = txtSearch.getText().toLowerCase().trim();
        String category = cbIngredientCategory.getValue();
        boolean allCat  = category == null || category.equals("All Categories");
        filteredIngredients.setPredicate(ing -> {
            boolean nameMatch = search.isEmpty() || ing.getName().toLowerCase().contains(search);
            boolean catMatch  = allCat || category.equals(ing.getCategory());
            return nameMatch && catMatch;
        });
    }

    private void applyPackagingFilter() {
        String search   = txtSearch.getText().toLowerCase().trim();
        String category = cbPackagingCategory.getValue();
        boolean allCat  = category == null || category.equals("All Categories");
        filteredPackaging.setPredicate(pkg -> {
            boolean nameMatch = search.isEmpty() || pkg.getName().toLowerCase().contains(search);
            boolean catMatch  = allCat || category.equals(pkg.getCategory());
            return nameMatch && catMatch;
        });
    }

    private void applyCookwareFilter() {
        String search   = txtSearch.getText().toLowerCase().trim();
        String category = cbCookwareCategory.getValue();
        boolean allCat  = category == null || category.equals("All Categories");
        filteredCookware.setPredicate(cw -> {
            boolean nameMatch = search.isEmpty()
                    || cw.getName().toLowerCase().contains(search)
                    || (cw.getBatchNo() != null && cw.getBatchNo().toLowerCase().contains(search));
            boolean catMatch = allCat || category.equals(cw.getCategory());
            return nameMatch && catMatch;
        });
    }

    // ── Status bar ────────────────────────────────────────────────────────────

    private void refreshIngredientStatus() {
        long low = ingredientMaster.stream().filter(Ingredient::isLowStock).count();
        lblStatus.setText("Ingredients: " + ingredientMaster.size() +
                (low > 0 ? "   |   ⚠ " + low + " low stock" : ""));
        updateAlertButtons();
    }

    private void refreshPackagingStatus() {
        long low = packagingMaster.stream().filter(Packaging::isLowStock).count();
        lblStatus.setText("Packaging items: " + packagingMaster.size() +
                (low > 0 ? "   |   ⚠ " + low + " low stock" : ""));
        updateAlertButtons();
    }

    private void refreshCookwareStatus() {
        long overdue = cookwareMaster.stream().filter(c -> "OVERDUE".equals(c.getDepreciationStatus())).count();
        long dueSoon = cookwareMaster.stream().filter(c -> "DUE SOON".equals(c.getDepreciationStatus())).count();
        String extra = "";
        if      (overdue > 0) extra = "   |   🔴 " + overdue + " overdue";
        else if (dueSoon > 0) extra = "   |   🟡 " + dueSoon + " due soon";
        lblStatus.setText("Cookware items: " + cookwareMaster.size() + extra);
        updateAlertButtons();
    }

    private void updateAlertButtons() {
        long totalLow = ingredientMaster.stream().filter(Ingredient::isLowStock).count()
                + packagingMaster.stream().filter(Packaging::isLowStock).count();
        btnLowStock.setStyle(totalLow > 0
                ? "-fx-background-color: #FFD900; -fx-border-radius: 8; -fx-border-color: #D1B200; -fx-text-fill: black; -fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand; -fx-effect: dropshadow(gaussian, #FFEE00, 12, 0.5, 0, 0);"
                : "-fx-background-color: #FFFF5C; -fx-text-fill: #374151; -fx-background-radius: 8; -fx-cursor: hand;");

        long totalDeprAlerts = cookwareMaster.stream().filter(c -> !"OK".equals(c.getDepreciationStatus())).count();
        btnDepreciationAlert.setStyle(totalDeprAlerts > 0
                ? "-fx-background-color: #FF0000; -fx-border-radius: 8; -fx-border-color: #A30000; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand; -fx-effect: dropshadow(gaussian, #A30000, 12, 0.5, 0, 0);"
                : "-fx-background-color: #FF5C5C; -fx-text-fill: white; ; -fx-background-radius: 8; -fx-cursor: hand;");
    }

    // ── Search / filter ───────────────────────────────────────────────────────

    @FXML
    private void filterTable() {
        applyIngredientFilter();
        applyPackagingFilter();
        applyCookwareFilter();
    }

    private void clearFilter() {
        cbIngredientCategory.setValue("All Categories");
        cbPackagingCategory.setValue("All Categories");
        cbCookwareCategory.setValue("All Categories");
        filteredIngredients.setPredicate(p -> true);
        filteredPackaging.setPredicate(p -> true);
        filteredCookware.setPredicate(p -> true);
    }

    // ── Add dialog routing ────────────────────────────────────────────────────

    @FXML
    private void openAddDialog() {
        if (!requireAdminAuth()) return;
        Tab selected = tabPane.getSelectionModel().getSelectedItem();
        if      (selected == tabPackaging) openAddPackagingDialog();
        else if (selected == tabCookware)  openAddCookwareDialog();
        else                               openAddIngredientDialog();
    }

    @FXML
    private void openManageCategories() {
        if (!requireAdminAuth()) return;
        Tab selected = tabPane.getSelectionModel().getSelectedItem();
        if      (selected == tabPackaging) openCategoryManager("Packaging Categories",  CategoryDAO.Type.PACKAGING,  cbPackagingCategory);
        else if (selected == tabCookware)  openCategoryManager("Cookware Categories",   CategoryDAO.Type.COOKWARE,   cbCookwareCategory);
        else                               openCategoryManager("Ingredient Categories", CategoryDAO.Type.INGREDIENT, cbIngredientCategory);
    }

    // ── CRUD — ingredients ────────────────────────────────────────────────────

    private void openAddIngredientDialog() {
        Dialog<IngredientResult> dialog = buildIngredientDialog(null);
        dialog.setTitle("Add New Ingredient");
        setDialogIcon(dialog, "Add.png");
        dialog.showAndWait().ifPresent(result -> AsyncDataLoader.runVoid(
                () -> {
                    try { ingredientDao.addIngredient(result.ingredient, result.categoryId); }
                    catch (DuplicateNameException e) { throw new RuntimeException("DUPLICATE:" + e.getMessage()); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> { AppCache.getInstance().invalidateIngredients(); loadIngredients(); },
                ex -> {
                    String msg = ex.getMessage();
                    if (msg != null && msg.startsWith("DUPLICATE:"))
                        showDuplicateError(msg.substring("DUPLICATE:".length()));
                    else showError("Failed to add ingredient", msg);
                }
        ));
    }

    private void openEditIngredientDialog(Ingredient existing) {
        Dialog<IngredientResult> dialog = buildIngredientDialog(existing);
        dialog.setTitle("Edit Ingredient");
        setDialogIcon(dialog, "Edit.png");
        dialog.showAndWait().ifPresent(result -> AsyncDataLoader.runVoid(
                () -> {
                    try { ingredientDao.updateIngredient(result.ingredient, result.categoryId); }
                    catch (DuplicateNameException e) { throw new RuntimeException("DUPLICATE:" + e.getMessage()); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> {
                    int idx = indexOf(ingredientMaster, existing.getId());
                    if (idx >= 0) ingredientMaster.set(idx, result.ingredient);
                    AppCache.getInstance().updateIngredientInCache(result.ingredient);
                    refreshIngredientStatus();
                },
                ex -> {
                    String msg = ex.getMessage();
                    if (msg != null && msg.startsWith("DUPLICATE:"))
                        showDuplicateError(msg.substring("DUPLICATE:".length()));
                    else showError("Failed to update ingredient", msg);
                }
        ));
    }

    private void confirmDeleteIngredient(Ingredient ing) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Ingredient");
        confirm.setHeaderText("Delete \"" + ing.getName() + "\"?");
        confirm.setContentText("This will also remove it from any linked menu items. This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn != ButtonType.OK) return;
            AsyncDataLoader.runVoid(
                    () -> {
                        try { ingredientDao.deleteIngredient(ing.getId()); }
                        catch (SQLException e) { throw new RuntimeException(e); }
                    },
                    () -> {
                        ingredientMaster.remove(ing);
                        AppCache.getInstance().removeIngredientFromCache(ing.getId());
                        refreshIngredientStatus();
                    },
                    ex -> showError("Failed to delete ingredient", ex.getMessage())
            );
        });
    }

    // ── CRUD — packaging ──────────────────────────────────────────────────────

    private void openAddPackagingDialog() {
        Dialog<PackagingResult> dialog = buildPackagingDialog(null);
        dialog.setTitle("Add Packaging / Utensil");
        setDialogIcon(dialog, "Add.png");
        dialog.showAndWait().ifPresent(result -> AsyncDataLoader.runVoid(
                () -> {
                    try { packagingDao.addPackaging(result.packaging, result.categoryId); }
                    catch (DuplicateNameException e) { throw new RuntimeException("DUPLICATE:" + e.getMessage()); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> { AppCache.getInstance().invalidatePackaging(); loadPackaging(); },
                ex -> {
                    String msg = ex.getMessage();
                    if (msg != null && msg.startsWith("DUPLICATE:"))
                        showDuplicateError(msg.substring("DUPLICATE:".length()));
                    else showError("Failed to add packaging", msg);
                }
        ));
    }

    private void openEditPackagingDialog(Packaging existing) {
        Dialog<PackagingResult> dialog = buildPackagingDialog(existing);
        dialog.setTitle("Edit Packaging / Utensil");
        setDialogIcon(dialog, "Edit.png");
        dialog.showAndWait().ifPresent(result -> AsyncDataLoader.runVoid(
                () -> {
                    try { packagingDao.updatePackaging(result.packaging, result.categoryId); }
                    catch (DuplicateNameException e) { throw new RuntimeException("DUPLICATE:" + e.getMessage()); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> {
                    int idx = indexOfPkg(packagingMaster, existing.getId());
                    if (idx >= 0) packagingMaster.set(idx, result.packaging);
                    AppCache.getInstance().invalidatePackaging();
                    refreshPackagingStatus();
                },
                ex -> {
                    String msg = ex.getMessage();
                    if (msg != null && msg.startsWith("DUPLICATE:"))
                        showDuplicateError(msg.substring("DUPLICATE:".length()));
                    else showError("Failed to update packaging", msg);
                }
        ));
    }

    private void confirmDeletePackaging(Packaging pkg) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Packaging");
        confirm.setHeaderText("Delete \"" + pkg.getName() + "\"?");
        confirm.setContentText("This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn != ButtonType.OK) return;
            AsyncDataLoader.runVoid(
                    () -> {
                        try { packagingDao.deletePackaging(pkg.getId()); }
                        catch (SQLException e) { throw new RuntimeException(e); }
                    },
                    () -> {
                        packagingMaster.remove(pkg);
                        AppCache.getInstance().invalidatePackaging();
                        refreshPackagingStatus();
                    },
                    ex -> showError("Failed to delete packaging", ex.getMessage())
            );
        });
    }

    // ── CRUD — cookware ───────────────────────────────────────────────────────

    private void openAddCookwareDialog() {
        Dialog<CookwareResult> dialog = buildCookwareDialog(null);
        dialog.setTitle("Add Cookware");
        setDialogIcon(dialog, "Add.png");
        dialog.showAndWait().ifPresent(result -> AsyncDataLoader.runVoid(
                () -> {
                    try { cookwareDao.addCookware(result.cookware, result.categoryId); }
                    catch (DuplicateNameException e) { throw new RuntimeException("DUPLICATE:" + e.getMessage()); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                this::loadCookware,
                ex -> {
                    String msg = ex.getMessage();
                    if (msg != null && msg.startsWith("DUPLICATE:"))
                        showDuplicateError(msg.substring("DUPLICATE:".length()));
                    else showError("Failed to add cookware", msg);
                }
        ));
    }

    private void openEditCookwareDialog(Cookware existing) {
        Dialog<CookwareResult> dialog = buildCookwareDialog(existing);
        dialog.setTitle("Edit Cookware");
        setDialogIcon(dialog, "Edit.png");
        dialog.showAndWait().ifPresent(result -> AsyncDataLoader.runVoid(
                () -> {
                    try { cookwareDao.updateCookware(result.cookware, result.categoryId); }
                    catch (DuplicateNameException e) { throw new RuntimeException("DUPLICATE:" + e.getMessage()); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> {
                    int idx = indexOfCookware(cookwareMaster, existing.getId());
                    if (idx >= 0) cookwareMaster.set(idx, result.cookware);
                    refreshCookwareStatus();
                },
                ex -> {
                    String msg = ex.getMessage();
                    if (msg != null && msg.startsWith("DUPLICATE:"))
                        showDuplicateError(msg.substring("DUPLICATE:".length()));
                    else showError("Failed to update cookware", msg);
                }
        ));
    }

    private void confirmDeleteCookware(Cookware cw) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Cookware");
        confirm.setHeaderText("Delete \"" + cw.getName() + "\"?");
        confirm.setContentText("This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn != ButtonType.OK) return;
            AsyncDataLoader.runVoid(
                    () -> {
                        try { cookwareDao.deleteCookware(cw.getId()); }
                        catch (SQLException e) { throw new RuntimeException(e); }
                    },
                    () -> {
                        cookwareMaster.remove(cw);
                        refreshCookwareStatus();
                    },
                    ex -> showError("Failed to delete cookware", ex.getMessage())
            );
        });
    }

    // ── Index helpers ─────────────────────────────────────────────────────────

    private static int indexOf(ObservableList<Ingredient> list, int id) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).getId() == id) return i;
        return -1;
    }
    private static int indexOfPkg(ObservableList<Packaging> list, int id) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).getId() == id) return i;
        return -1;
    }
    private static int indexOfCookware(ObservableList<Cookware> list, int id) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).getId() == id) return i;
        return -1;
    }

    // ── Alert dialogs ─────────────────────────────────────────────────────────

    @FXML
    private void showLowStockAlert() {
        AsyncDataLoader.run(
                () -> {
                    try {
                        List<Ingredient> lowIng = ingredientDao.getLowStockIngredients();
                        List<Packaging>  lowPkg = packagingDao.getLowStockPackaging();
                        return new Object[]{ lowIng, lowPkg };
                    } catch (SQLException e) { throw new RuntimeException(e); }
                },
                result -> {
                    @SuppressWarnings("unchecked") List<Ingredient> lowIng = (List<Ingredient>) result[0];
                    @SuppressWarnings("unchecked") List<Packaging>  lowPkg = (List<Packaging>)  result[1];

                    if (lowIng.isEmpty() && lowPkg.isEmpty()) {
                        Alert alert = new Alert(Alert.AlertType.INFORMATION, "All items are sufficiently stocked.");
                        setDialogIcon(alert, "Warning.png");
                        alert.show();
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    if (!lowIng.isEmpty()) {
                        sb.append("── Ingredients ──\n");
                        for (Ingredient ing : lowIng)
                            sb.append(String.format("• %s — %s (min: %s)%n",
                                    ing.getName(),
                                    UnitConverter.format(ing.getQuantity(),          ing.getUnit()),
                                    UnitConverter.format(ing.getLowStockThreshold(), ing.getUnit())));
                    }
                    if (!lowPkg.isEmpty()) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append("── Packaging & Utensils ──\n");
                        for (Packaging pkg : lowPkg)
                            sb.append(String.format("• %s — %.2f %s (min: %.2f %s)%n",
                                    pkg.getName(), pkg.getQuantity(), pkg.getUnit(),
                                    pkg.getLowStockThreshold(), pkg.getUnit()));
                    }
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Low Stock Warning");
                    alert.setHeaderText((lowIng.size() + lowPkg.size()) + " item(s) are running low:");
                    alert.setContentText(sb.toString());
                    alert.getDialogPane().setMinWidth(480);
                    setDialogIcon(alert, "Warning.png");
                    alert.show();
                },
                ex -> showError("Failed to fetch low stock items", ex.getMessage())
        );
    }

    @FXML
    private void showDepreciationAlert() {
        AsyncDataLoader.run(
                () -> {
                    try { return cookwareDao.getDepreciationAlerts(30); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                alerts -> {
                    if (alerts.isEmpty()) {
                        Alert alert = new Alert(Alert.AlertType.INFORMATION, "All cookware is within its depreciation period.");
                        setDialogIcon(alert, "Message.png");
                        alert.show();
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    long overdue = alerts.stream().filter(c -> "OVERDUE".equals(c.getDepreciationStatus())).count();
                    long soon    = alerts.stream().filter(c -> "DUE SOON".equals(c.getDepreciationStatus())).count();
                    if (overdue > 0) {
                        sb.append("── Overdue ──\n");
                        for (Cookware cw : alerts) {
                            if (!"OVERDUE".equals(cw.getDepreciationStatus())) continue;
                            LocalDate d = cw.getDepreciationDate();
                            sb.append(String.format("• %s [Batch %s] — was due %s (%d days ago) | Qty: %d%n",
                                    cw.getName(), cw.getBatchNo(),
                                    d != null ? d.format(DATE_FMT) : "N/A",
                                    Math.abs(cw.getDaysUntilDepreciation()), cw.getQuantity()));
                        }
                    }
                    if (soon > 0) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append("── Due Soon (within 30 days) ──\n");
                        for (Cookware cw : alerts) {
                            if (!"DUE SOON".equals(cw.getDepreciationStatus())) continue;
                            LocalDate d = cw.getDepreciationDate();
                            sb.append(String.format("• %s [Batch %s] — due %s (%d days left) | Qty: %d%n",
                                    cw.getName(), cw.getBatchNo(),
                                    d != null ? d.format(DATE_FMT) : "N/A",
                                    cw.getDaysUntilDepreciation(), cw.getQuantity()));
                        }
                    }
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Cookware Depreciation Alert");
                    alert.setHeaderText(overdue + " overdue, " + soon + " due soon:");
                    alert.setContentText(sb.toString());
                    alert.getDialogPane().setMinWidth(520);
                    setDialogIcon(alert, "Message.png");
                    alert.show();
                },
                ex -> showError("Failed to fetch depreciation alerts", ex.getMessage())
        );
    }

    // ── Column setup ──────────────────────────────────────────────────────────

    private void setupIngredientColumns() {
        iColName.setCellValueFactory(new PropertyValueFactory<>("name"));
        iColCategory.setCellValueFactory(new PropertyValueFactory<>("category"));
        iColCategory.setCellFactory(col -> categoryBadgeCell());
        iColQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        iColUnit.setCellValueFactory(new PropertyValueFactory<>("unit"));
        iColPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        iColThreshold.setCellValueFactory(new PropertyValueFactory<>("lowStockThreshold"));

        // Price column
        iColPrice.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });

        // Quantity: number only — unit label lives in the Unit column
        iColQuantity.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); return; }
                Ingredient ing = getTableView().getItems().get(getIndex());
                // Convert to display scale (e.g. 2500 g -> show "2.5"), unit column shows "kg"
                setText(UnitConverter.formatNum(UnitConverter.toDisplayValue(val, ing.getUnit())));
            }
        });

        // Unit: show the smart display unit ("kg" when stored as g >= 1000, else "g")
        iColUnit.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); return; }
                Ingredient ing = getTableView().getItems().get(getIndex());
                setText(UnitConverter.displayUnit(ing.getQuantity(), ing.getUnit()));
            }
        });

        // Threshold: number only, scaled to match the display unit
        iColThreshold.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); return; }
                Ingredient ing = getTableView().getItems().get(getIndex());
                setText(UnitConverter.formatNum(UnitConverter.toDisplayValue(val, ing.getUnit())));
            }
        });

        // Status: low stock indicator
        iColStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                Ingredient ing = getTableView().getItems().get(getIndex());
                if (ing.isLowStock()) { setText("⚠ LOW"); setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;"); }
                else                  { setText("✓ OK");  setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;"); }
            }
        });

        // Actions
        iColActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = actionBtn("Edit",   "#1976d2");
            private final Button btnDelete = actionBtn("Delete", "#e53935");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setOnAction(e -> {
                    if (!requireAdminAuth()) return;
                    openEditIngredientDialog(getTableView().getItems().get(getIndex()));
                });
                btnDelete.setOnAction(e -> {
                    if (!requireAdminAuth()) return;
                    confirmDeleteIngredient(getTableView().getItems().get(getIndex()));
                });
            }
            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void setupPackagingColumns() {
        pColName.setCellValueFactory(new PropertyValueFactory<>("name"));
        pColCategory.setCellValueFactory(new PropertyValueFactory<>("category"));
        pColCategory.setCellFactory(col -> categoryBadgeCell());
        pColQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        pColUnit.setCellValueFactory(new PropertyValueFactory<>("unit"));
        pColPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        pColThreshold.setCellValueFactory(new PropertyValueFactory<>("lowStockThreshold"));

        pColPrice.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });
        pColQuantity.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });
        pColStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                Packaging pkg = getTableView().getItems().get(getIndex());
                if (pkg.isLowStock()) { setText("⚠ LOW"); setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;"); }
                else                  { setText("✓ OK");  setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;"); }
            }
        });
        pColActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = actionBtn("Edit",   "#1976d2");
            private final Button btnDelete = actionBtn("Delete", "#e53935");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setOnAction(e -> {
                    if (!requireAdminAuth()) return;
                    openEditPackagingDialog(getTableView().getItems().get(getIndex()));
                });
                btnDelete.setOnAction(e -> {
                    if (!requireAdminAuth()) return;
                    confirmDeletePackaging(getTableView().getItems().get(getIndex()));
                });
            }
            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void setupCookwareColumns() {
        cColName.setCellValueFactory(new PropertyValueFactory<>("name"));
        cColCategory.setCellValueFactory(new PropertyValueFactory<>("category"));
        cColCategory.setCellFactory(col -> categoryBadgeCell());
        cColQty.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        cColBatchNo.setCellValueFactory(new PropertyValueFactory<>("batchNo"));

        cColDateBought.setCellValueFactory(new PropertyValueFactory<>("dateBought"));
        cColDateBought.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(LocalDate val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : val.format(DATE_FMT));
            }
        });

        cColDeprMonths.setCellValueFactory(new PropertyValueFactory<>("depreciationMonths"));
        cColDeprMonths.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Integer val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); return; }
                int yrs = val / 12, mos = val % 12;
                if      (yrs == 0) setText(mos + " mo");
                else if (mos == 0) setText(yrs + " yr");
                else               setText(yrs + " yr " + mos + " mo");
            }
        });

        cColDeprDate.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(LocalDate val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); return; }
                LocalDate d = getTableView().getItems().get(getIndex()).getDepreciationDate();
                setText(d != null ? d.format(DATE_FMT) : "—");
            }
        });

        cColCost.setCellValueFactory(new PropertyValueFactory<>("purchaseCost"));
        cColCost.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });

        cColValue.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); return; }
                setText(String.format("₱ %.2f", getTableView().getItems().get(getIndex()).getCurrentValue()));
            }
        });

        cColCondition.setCellValueFactory(new PropertyValueFactory<>("condition"));
        cColCondition.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); setStyle(""); return; }
                setText(val);
                switch (val) {
                    case Cookware.STATUS_GOOD         -> setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;");
                    case Cookware.STATUS_NEEDS_REPAIR -> setStyle("-fx-text-fill: #f57c00; -fx-font-weight: bold;");
                    case Cookware.STATUS_CONDEMNED    -> setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;");
                    default                           -> setStyle("");
                }
            }
        });

        cColDeprStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                String status = getTableView().getItems().get(getIndex()).getDepreciationStatus();
                switch (status) {
                    case "OVERDUE"  -> { setText("🔴 OVERDUE");  setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;"); }
                    case "DUE SOON" -> { setText("🟡 DUE SOON"); setStyle("-fx-text-fill: #f57c00; -fx-font-weight: bold;"); }
                    default         -> { setText("🟢 OK");       setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;"); }
                }
            }
        });

        cColActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = actionBtn("Edit",   "#1976d2");
            private final Button btnDelete = actionBtn("Delete", "#e53935");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setOnAction(e -> {
                    if (!requireAdminAuth()) return;
                    openEditCookwareDialog(getTableView().getItems().get(getIndex()));
                });
                btnDelete.setOnAction(e -> {
                    if (!requireAdminAuth()) return;
                    confirmDeleteCookware(getTableView().getItems().get(getIndex()));
                });
            }
            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    // ── Dialog builders ───────────────────────────────────────────────────────

    private record IngredientResult(Ingredient ingredient, Integer categoryId) {}
    private record PackagingResult(Packaging packaging, Integer categoryId) {}
    private record CookwareResult(Cookware cookware, Integer categoryId) {}

    private Dialog<IngredientResult> buildIngredientDialog(Ingredient existing) {
        Dialog<IngredientResult> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField        tfName         = new TextField();
        TextField        tfQuantity     = new TextField();
        // BASE UNITS ONLY — kg and L are display aliases, never stored in DB
        // Full unit list — non-base units are auto-converted to g/ml on save
        ComboBox<String> cbUnit         = new ComboBox<>(FXCollections.observableArrayList(
                "g", "kg", "ml", "L", "tsp", "tbsp", "cup",
                "pcs", "slice", "pack", "sachet", "bottle", "can", "bunch", "loaf", "sheet",
                "oz", "lb"));
        TextField        tfPrice        = new TextField();
        TextField        tfPriceQty     = new TextField(); // "per X" denominator
        TextField        tfThreshold    = new TextField();
        ComboBox<String> cbCategory     = buildCategoryCombo(CategoryDAO.Type.INGREDIENT);
        cbUnit.setPromptText("Select unit");
        tfPriceQty.setPromptText("e.g. 500");

        // Hint label
        Label lblUnitHint = new Label("Non-base units (kg, oz, tsp…) are auto-converted to g/ml on save.");
        lblUnitHint.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 10px;");

        // Price ratio hint — shows e.g. "= ₱0.30 per g"
        Label lblPriceHint = new Label();
        lblPriceHint.setStyle("-fx-text-fill: #1976d2; -fx-font-size: 10px; -fx-font-style: italic;");
        Runnable updatePriceHint = () -> {
            try {
                double price    = Double.parseDouble(tfPrice.getText().trim());
                double priceQty = Double.parseDouble(tfPriceQty.getText().trim());
                String unit     = cbUnit.getValue() != null ? cbUnit.getValue() : "";
                if (priceQty <= 0) { lblPriceHint.setText(""); return; }
                // Resolve base unit for the hint label
                String baseUnit = switch (unit.toLowerCase()) {
                    case "kg","g","oz","lb","tsp","tbsp","cup" -> "g";
                    case "l","ml" -> "ml";
                    default -> unit;
                };
                double perBase  = price / UnitConverter.toInventoryBase(priceQty, unit, baseUnit);
                lblPriceHint.setText(String.format("= ₱%.4f per %s", perBase, baseUnit));
            } catch (NumberFormatException e) { lblPriceHint.setText(""); }
        };

        // Live quantity preview
        Label lblPreview = new Label();
        lblPreview.setStyle("-fx-text-fill: #1976d2; -fx-font-size: 11px; -fx-font-weight: bold;");
        Runnable updatePreview = () -> {
            try {
                double qty  = Double.parseDouble(tfQuantity.getText().trim());
                String unit = cbUnit.getValue();
                if (unit == null) { lblPreview.setText(""); return; }
                String base = switch (unit.toLowerCase()) {
                    case "kg","g","oz","lb","tsp","tbsp","cup" -> "g";
                    case "l","ml" -> "ml";
                    default -> unit;
                };
                if (unit.equalsIgnoreCase("l") || unit.equalsIgnoreCase("ml")) base = "ml";
                double stored = UnitConverter.toInventoryBase(qty, unit, base);
                if (unit.equalsIgnoreCase(base)) {
                    lblPreview.setText("→ stored as: " + UnitConverter.format(stored, base));
                } else {
                    lblPreview.setText("→ stored as: " + UnitConverter.format(stored, base) +
                            "  (converted from " + UnitConverter.formatNum(qty) + " " + unit + ")");
                }
            } catch (NumberFormatException e) { lblPreview.setText(""); }
        };

        if (existing != null) {
            tfName.setText(existing.getName());
            String storedUnit      = existing.getUnit();
            double storedQty       = existing.getQuantity();
            double storedThreshold = existing.getLowStockThreshold();
            if ("kg".equals(storedUnit) || "L".equals(storedUnit)) {
                storedQty       *= 1000;
                storedThreshold *= 1000;
                storedUnit       = UnitConverter.toBaseUnit(storedUnit);
            }
            tfQuantity.setText(UnitConverter.formatNum(storedQty));
            cbUnit.setValue(storedUnit);
            tfPrice.setText(String.valueOf(existing.getPrice()));
            tfPriceQty.setText(UnitConverter.formatNum(existing.getPriceQuantity()));
            tfThreshold.setText(UnitConverter.formatNum(storedThreshold));
            cbCategory.setValue(existing.getCategory().isBlank() ? null : existing.getCategory());
        } else {
            tfPriceQty.setText("1"); // default: price per 1 unit
        }

        // Price ratio row — label + inline fields: [₱ ___] per [___] [unit]
        Label lblPricePer = new Label("Price (₱):");
        HBox priceRatioRow = new HBox(6);
        priceRatioRow.setAlignment(Pos.CENTER_LEFT);
        tfPrice.setPrefWidth(90);
        tfPriceQty.setPrefWidth(70);
        Label lblPer = new Label("per");
        Label lblUnitEcho = new Label(cbUnit.getValue() != null ? cbUnit.getValue() : "unit");
        lblUnitEcho.setStyle("-fx-font-weight: bold;");
        cbUnit.valueProperty().addListener((o, a, b) -> {
            lblUnitEcho.setText(b != null ? b : "unit");
            updatePriceHint.run();
        });
        priceRatioRow.getChildren().addAll(tfPrice, lblPer, tfPriceQty, lblUnitEcho);

        GridPane grid = buildFormGrid();
        grid.add(new Label("Ingredient Name:"),    0, 0); grid.add(tfName,        1, 0);
        grid.add(new Label("Category:"),           0, 1); grid.add(cbCategory,    1, 1);
        grid.add(new Label("Quantity:"),           0, 2); grid.add(tfQuantity,    1, 2);
        grid.add(new Label("Unit:"),               0, 3); grid.add(cbUnit,        1, 3);
        grid.add(new Label(""),                    0, 4); grid.add(lblUnitHint,   1, 4);
        grid.add(new Label(""),                    0, 5); grid.add(lblPreview,    1, 5);
        grid.add(lblPricePer,                      0, 6); grid.add(priceRatioRow, 1, 6);
        grid.add(new Label(""),                    0, 7); grid.add(lblPriceHint,  1, 7);
        grid.add(new Label("Low Stock Alert At:"), 0, 8); grid.add(tfThreshold,  1, 8);
        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank()     || tfQuantity.getText().isBlank() ||
                        cbUnit.getValue() == null      || tfPrice.getText().isBlank()    ||
                        tfPriceQty.getText().isBlank() || tfThreshold.getText().isBlank());
        tfName.textProperty().addListener((o, a, b)      -> validate.run());
        tfQuantity.textProperty().addListener((o, a, b)  -> { validate.run(); updatePreview.run(); });
        cbUnit.valueProperty().addListener((o, a, b)     -> { validate.run(); updatePreview.run(); });
        tfPrice.textProperty().addListener((o, a, b)     -> { validate.run(); updatePriceHint.run(); });
        tfPriceQty.textProperty().addListener((o, a, b)  -> { validate.run(); updatePriceHint.run(); });
        tfThreshold.textProperty().addListener((o, a, b) -> validate.run());
        updatePreview.run();
        updatePriceHint.run();

        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                String selectedUnit = cbUnit.getValue();
                String baseUnit = switch (selectedUnit == null ? "" : selectedUnit.toLowerCase()) {
                    case "kg","g","oz","lb","tsp","tbsp","cup" -> "g";
                    case "l","ml" -> "ml";
                    default -> selectedUnit != null ? selectedUnit : "pcs";
                };
                if (selectedUnit != null &&
                        (selectedUnit.equalsIgnoreCase("l") || selectedUnit.equalsIgnoreCase("ml")))
                    baseUnit = "ml";
                double qty       = UnitConverter.toInventoryBase(
                        Double.parseDouble(tfQuantity.getText().trim()), selectedUnit, baseUnit);
                double threshold = UnitConverter.toInventoryBase(
                        Double.parseDouble(tfThreshold.getText().trim()), selectedUnit, baseUnit);
                // price_quantity is also converted to base unit so the stored ratio is always per base unit
                double rawPriceQty = Double.parseDouble(tfPriceQty.getText().trim());
                double priceQtyInBase = UnitConverter.toInventoryBase(rawPriceQty, selectedUnit, baseUnit);
                String unit      = baseUnit;
                Ingredient ing = new Ingredient(
                        existing != null ? existing.getId() : 0,
                        tfName.getText().trim(), qty, unit,
                        Double.parseDouble(tfPrice.getText().trim()),
                        priceQtyInBase,
                        threshold, cbCategory.getValue()
                );
                Integer catId = resolveId(CategoryDAO.Type.INGREDIENT, cbCategory.getValue());
                return new IngredientResult(ing, catId);
            } catch (NumberFormatException e) {
                showError("Invalid input", "Quantity, Price, Price Quantity, and Low Stock values must be numbers.");
                return null;
            } catch (SQLException e) {
                showError("DB error", e.getMessage());
                return null;
            }
        });
        return dialog;
    }

    private Dialog<PackagingResult> buildPackagingDialog(Packaging existing) {
        Dialog<PackagingResult> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField        tfName      = new TextField();
        TextField        tfQuantity  = new TextField();
        ComboBox<String> cbUnit      = new ComboBox<>(FXCollections.observableArrayList("pcs", "boxes", "rolls", "packs", "sets", "bags"));
        TextField        tfPrice     = new TextField();
        TextField        tfPriceQty  = new TextField();
        TextField        tfThreshold = new TextField();
        ComboBox<String> cbCategory  = buildCategoryCombo(CategoryDAO.Type.PACKAGING);
        cbUnit.setPromptText("Select unit");
        tfPriceQty.setPromptText("e.g. 100");

        // Price ratio hint — shows e.g. "= ₱0.50 per pc"
        Label lblPriceHint = new Label();
        lblPriceHint.setStyle("-fx-text-fill: #1976d2; -fx-font-size: 10px; -fx-font-style: italic;");
        Runnable updatePriceHint = () -> {
            try {
                double price    = Double.parseDouble(tfPrice.getText().trim());
                double priceQty = Double.parseDouble(tfPriceQty.getText().trim());
                String unit     = cbUnit.getValue() != null ? cbUnit.getValue() : "";
                if (priceQty <= 0) { lblPriceHint.setText(""); return; }
                lblPriceHint.setText(String.format("= ₱%.4f per %s", price / priceQty, unit));
            } catch (NumberFormatException e) { lblPriceHint.setText(""); }
        };

        if (existing != null) {
            tfName.setText(existing.getName());
            tfQuantity.setText(String.valueOf(existing.getQuantity()));
            cbUnit.setValue(existing.getUnit());
            tfPrice.setText(String.valueOf(existing.getPrice()));
            tfPriceQty.setText(String.valueOf(existing.getPriceQuantity()));
            tfThreshold.setText(String.valueOf(existing.getLowStockThreshold()));
            cbCategory.setValue(existing.getCategory().isBlank() ? null : existing.getCategory());
        } else {
            tfPriceQty.setText("1");
        }

        // Price ratio row — [₱ ___] per [___] [unit]
        Label lblUnitEcho = new Label(cbUnit.getValue() != null ? cbUnit.getValue() : "unit");
        lblUnitEcho.setStyle("-fx-font-weight: bold;");
        cbUnit.valueProperty().addListener((o, a, b) -> {
            lblUnitEcho.setText(b != null ? b : "unit");
            updatePriceHint.run();
        });
        tfPrice.setPrefWidth(90);
        tfPriceQty.setPrefWidth(70);
        HBox priceRatioRow = new HBox(6, tfPrice, new Label("per"), tfPriceQty, lblUnitEcho);
        priceRatioRow.setAlignment(Pos.CENTER_LEFT);

        GridPane grid = buildFormGrid();
        grid.add(new Label("Packaging / Utensil:"),  0, 0); grid.add(tfName,        1, 0);
        grid.add(new Label("Category:"),             0, 1); grid.add(cbCategory,    1, 1);
        grid.add(new Label("Quantity:"),             0, 2); grid.add(tfQuantity,    1, 2);
        grid.add(new Label("Unit:"),                 0, 3); grid.add(cbUnit,        1, 3);
        grid.add(new Label("Price (₱):"),            0, 4); grid.add(priceRatioRow, 1, 4);
        grid.add(new Label(""),                      0, 5); grid.add(lblPriceHint,  1, 5);
        grid.add(new Label("Low Stock Alert At:"),   0, 6); grid.add(tfThreshold,   1, 6);
        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank()     || tfQuantity.getText().isBlank() ||
                        cbUnit.getValue() == null      || tfPrice.getText().isBlank()    ||
                        tfPriceQty.getText().isBlank() || tfThreshold.getText().isBlank());
        tfName.textProperty().addListener((o, a, b)      -> validate.run());
        tfQuantity.textProperty().addListener((o, a, b)  -> validate.run());
        cbUnit.valueProperty().addListener((o, a, b)     -> validate.run());
        tfPrice.textProperty().addListener((o, a, b)     -> { validate.run(); updatePriceHint.run(); });
        tfPriceQty.textProperty().addListener((o, a, b)  -> { validate.run(); updatePriceHint.run(); });
        tfThreshold.textProperty().addListener((o, a, b) -> validate.run());
        updatePriceHint.run();

        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                Packaging pkg = new Packaging(
                        existing != null ? existing.getId() : 0,
                        tfName.getText().trim(),
                        Double.parseDouble(tfQuantity.getText().trim()),
                        cbUnit.getValue(),
                        Double.parseDouble(tfPrice.getText().trim()),
                        Double.parseDouble(tfPriceQty.getText().trim()),
                        Double.parseDouble(tfThreshold.getText().trim()),
                        cbCategory.getValue()
                );
                Integer catId = resolveId(CategoryDAO.Type.PACKAGING, cbCategory.getValue());
                return new PackagingResult(pkg, catId);
            } catch (NumberFormatException e) {
                showError("Invalid input", "Quantity, Price, Price Quantity, and Low Stock values must be numbers.");
                return null;
            } catch (SQLException e) {
                showError("DB error", e.getMessage());
                return null;
            }
        });
        return dialog;
    }

    private Dialog<CookwareResult> buildCookwareDialog(Cookware existing) {
        Dialog<CookwareResult> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setMinWidth(420);

        TextField        tfName       = new TextField();
        TextField        tfQty        = new TextField();
        TextField        tfBatchNo    = new TextField();
        DatePicker       dpDateBought = new DatePicker();
        TextField        tfDeprMonths = new TextField();
        TextField        tfCost       = new TextField();
        ComboBox<String> cbCondition  = new ComboBox<>(FXCollections.observableArrayList(
                Cookware.STATUS_GOOD, Cookware.STATUS_NEEDS_REPAIR, Cookware.STATUS_CONDEMNED));
        TextArea         taNotes      = new TextArea();
        ComboBox<String> cbCategory   = buildCategoryCombo(CategoryDAO.Type.COOKWARE);

        dpDateBought.setPromptText("Select date");
        cbCondition.setPromptText("Select condition");
        taNotes.setPromptText("Optional remarks...");
        taNotes.setPrefRowCount(2);
        taNotes.setWrapText(true);
        tfDeprMonths.setPromptText("e.g. 24 (= 2 years)");

        Label lblDeprPreview = new Label("Replace by: —");
        lblDeprPreview.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 11px;");
        Runnable updatePreview = () -> {
            LocalDate bd = dpDateBought.getValue();
            String mo = tfDeprMonths.getText().trim();
            if (bd != null && mo.matches("\\d+")) {
                try { lblDeprPreview.setText("Replace by: " + bd.plusMonths(Integer.parseInt(mo)).format(DATE_FMT)); }
                catch (NumberFormatException ignored) { lblDeprPreview.setText("Replace by: —"); }
            } else { lblDeprPreview.setText("Replace by: —"); }
        };
        dpDateBought.valueProperty().addListener((o, a, b) -> updatePreview.run());
        tfDeprMonths.textProperty().addListener((o, a, b)  -> updatePreview.run());

        if (existing != null) {
            tfName.setText(existing.getName());
            tfQty.setText(String.valueOf(existing.getQuantity()));
            tfBatchNo.setText(existing.getBatchNo());
            dpDateBought.setValue(existing.getDateBought());
            tfDeprMonths.setText(String.valueOf(existing.getDepreciationMonths()));
            tfCost.setText(String.valueOf(existing.getPurchaseCost()));
            cbCondition.setValue(existing.getCondition());
            taNotes.setText(existing.getNotes() != null ? existing.getNotes() : "");
            cbCategory.setValue(existing.getCategory().isBlank() ? null : existing.getCategory());
            updatePreview.run();
        }

        GridPane grid = buildFormGrid();
        grid.add(new Label("Cookware Name:"),         0, 0); grid.add(tfName,         1, 0);
        grid.add(new Label("Category:"),              0, 1); grid.add(cbCategory,     1, 1);
        grid.add(new Label("Quantity:"),              0, 2); grid.add(tfQty,          1, 2);
        grid.add(new Label("Batch No.:"),             0, 3); grid.add(tfBatchNo,      1, 3);
        grid.add(new Label("Date Bought:"),           0, 4); grid.add(dpDateBought,   1, 4);
        grid.add(new Label("Depreciation (months):"), 0, 5); grid.add(tfDeprMonths,  1, 5);
        grid.add(new Label(""),                       0, 6); grid.add(lblDeprPreview, 1, 6);
        grid.add(new Label("Purchase Cost (₱):"),    0, 7); grid.add(tfCost,         1, 7);
        grid.add(new Label("Condition:"),             0, 8); grid.add(cbCondition,    1, 8);
        grid.add(new Label("Notes:"),                 0, 9); grid.add(taNotes,        1, 9);
        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank()    || tfQty.getText().isBlank() ||
                        dpDateBought.getValue() == null || tfDeprMonths.getText().isBlank() ||
                        tfCost.getText().isBlank()    || cbCondition.getValue() == null);
        tfName.textProperty().addListener((o, a, b)       -> validate.run());
        tfQty.textProperty().addListener((o, a, b)        -> validate.run());
        dpDateBought.valueProperty().addListener((o, a, b)-> validate.run());
        tfDeprMonths.textProperty().addListener((o, a, b) -> validate.run());
        tfCost.textProperty().addListener((o, a, b)       -> validate.run());
        cbCondition.valueProperty().addListener((o, a, b) -> validate.run());

        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                Cookware cw = new Cookware(
                        existing != null ? existing.getId() : 0,
                        tfName.getText().trim(), dpDateBought.getValue(),
                        tfBatchNo.getText().trim(),
                        Integer.parseInt(tfDeprMonths.getText().trim()),
                        Double.parseDouble(tfCost.getText().trim()),
                        Integer.parseInt(tfQty.getText().trim()),
                        cbCondition.getValue(), taNotes.getText().trim(),
                        cbCategory.getValue()
                );
                Integer catId = resolveId(CategoryDAO.Type.COOKWARE, cbCategory.getValue());
                return new CookwareResult(cw, catId);
            } catch (NumberFormatException e) {
                showError("Invalid input", "Quantity, Depreciation months, and Cost must be valid numbers.");
                return null;
            } catch (SQLException e) {
                showError("DB error", e.getMessage());
                return null;
            }
        });
        return dialog;
    }

    // ── Category manager dialog ────────────────────────────────────────────────

    private void openCategoryManager(String title, CategoryDAO.Type type, ComboBox<String> filterCombo) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(title);
        setDialogIcon(dialog, "Ingredient.png");
        dialog.setHeaderText("Add, rename, or remove categories.");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().setMinWidth(400);

        ObservableList<String> categoryItems = FXCollections.observableArrayList();
        ListView<String> listView = new ListView<>(categoryItems);
        listView.setPrefHeight(220);
        listView.setStyle("-fx-background-radius: 8;");

        Runnable refreshList = () -> {
            try { categoryItems.setAll(categoryDao.getCategories(type)); }
            catch (SQLException e) { showError("Failed to load categories", e.getMessage()); }
        };
        refreshList.run();

        TextField tfNew  = new TextField();
        tfNew.setPromptText("New category name...");
        tfNew.setPrefWidth(220);
        Button btnAddCat = new Button("＋ Add");
        btnAddCat.setStyle("-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;");
        btnAddCat.setOnAction(e -> {
            String name = tfNew.getText().trim();
            if (name.isBlank()) return;
            try {
                categoryDao.addCategory(type, name);
                tfNew.clear();
                refreshList.run();
                loadCategoryCombo(filterCombo, type);
            } catch (SQLException ex) { showError("Failed to add category", ex.getMessage()); }
        });
        tfNew.setOnAction(e -> btnAddCat.fire());

        Button btnRename = new Button("✏ Rename");
        Button btnDelete = new Button("✕ Delete");
        btnRename.setStyle("-fx-background-color: #f57c00; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;");
        btnDelete.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;");
        btnRename.setDisable(true);
        btnDelete.setDisable(true);

        listView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            boolean selected = newVal != null;
            btnRename.setDisable(!selected);
            btnDelete.setDisable(!selected);
        });

        btnRename.setOnAction(e -> {
            String selected = listView.getSelectionModel().getSelectedItem();
            if (selected == null) return;
            TextInputDialog rd = new TextInputDialog(selected);
            rd.setTitle("Rename Category");
            rd.setHeaderText("Rename \"" + selected + "\"");
            rd.setContentText("New name:");
            rd.showAndWait().ifPresent(newName -> {
                if (newName.isBlank() || newName.equals(selected)) return;
                try {
                    categoryDao.renameCategory(type, selected, newName);
                    refreshList.run();
                    loadCategoryCombo(filterCombo, type);
                    loadAll();
                } catch (SQLException ex) { showError("Failed to rename category", ex.getMessage()); }
            });
        });

        btnDelete.setOnAction(e -> {
            String selected = listView.getSelectionModel().getSelectedItem();
            if (selected == null) return;
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Delete Category");
            confirm.setHeaderText("Delete \"" + selected + "\"?");
            confirm.setContentText("Items in this category will become Uncategorized. This cannot be undone.");
            confirm.showAndWait().ifPresent(btn -> {
                if (btn != ButtonType.OK) return;
                try {
                    categoryDao.deleteCategory(type, selected);
                    refreshList.run();
                    loadCategoryCombo(filterCombo, type);
                    loadAll();
                } catch (SQLException ex) { showError("Failed to delete category", ex.getMessage()); }
            });
        });

        HBox addRow    = new HBox(8, tfNew, btnAddCat);
        addRow.setAlignment(Pos.CENTER_LEFT);
        HBox actionRow = new HBox(8, btnRename, btnDelete);
        actionRow.setAlignment(Pos.CENTER_LEFT);
        Label lblHint  = new Label("Select a category to rename or delete it.");
        lblHint.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 11px;");

        VBox content = new VBox(10, addRow, listView, actionRow, lblHint);
        content.setPadding(new Insets(16));
        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    // ── Shared helpers ────────────────────────────────────────────────────────

    private ComboBox<String> buildCategoryCombo(CategoryDAO.Type type) {
        ComboBox<String> cb = new ComboBox<>();
        cb.setPromptText("(No category)");
        cb.setPrefWidth(200);
        try { cb.setItems(categoryDao.getObservableCategories(type)); }
        catch (SQLException e) { /* leave empty */ }
        return cb;
    }

    private <T> TableCell<T, String> categoryBadgeCell() {
        return new TableCell<>() {
            private final Label pill = new Label();
            {
                pill.setStyle("-fx-background-color: #e3f2fd; -fx-text-fill: #1565c0; " +
                        "-fx-background-radius: 10; -fx-padding: 2 8 2 8; " +
                        "-fx-font-size: 11px; -fx-font-weight: bold;");
            }
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null || val.isBlank()) { setGraphic(null); setText(null); }
                else { pill.setText(val); setGraphic(pill); setText(null); }
            }
        };
    }

    private Integer resolveId(CategoryDAO.Type type, String name) throws SQLException {
        if (name == null || name.isBlank()) return null;
        return categoryDao.getCategoryId(type, name);
    }

    private GridPane buildFormGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(10); grid.setVgap(10);
        grid.setPadding(new Insets(20));
        return grid;
    }

    private Button actionBtn(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white; " +
                "-fx-font-size: 11px; -fx-cursor: hand;");
        return btn;
    }

    private void setDialogIcon(Dialog<?> dialog, String imageName) {
        URL imageUrl = getClass().getResource(DIALOG_ICON_PATH + imageName);
        if (imageUrl == null) {
            System.err.println("Dialog icon not found: " + DIALOG_ICON_PATH + imageName);
            return;
        }

        Image icon = new Image(imageUrl.toExternalForm());
        Stage stage = (Stage) dialog.getDialogPane().getScene().getWindow();
        stage.getIcons().setAll(icon);
    }

    // ── Admin auth guard ──────────────────────────────────────────────────────

    private boolean requireAdminAuth() {
        if (SessionManager.getInstance().isAdmin()) return true;

        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Admin Required");
        dialog.setHeaderText("🔒 Admin Access Required");
        setDialogIcon(dialog, "Role.png");

        Label msg = new Label("You need an Admin to use this function.\nPlease enter the Admin password to continue.");
        msg.setStyle("-fx-text-fill: #374151; -fx-font-size: 12px;");
        PasswordField pfPassword = new PasswordField();
        pfPassword.setPromptText("Admin password...");
        pfPassword.setPrefWidth(240);
        Label lblError = new Label();
        lblError.setStyle("-fx-text-fill: #e53935; -fx-font-size: 11px;");
        lblError.setVisible(false);

        VBox content = new VBox(10, msg, pfPassword, lblError);
        content.setPadding(new Insets(16, 16, 4, 16));
        dialog.getDialogPane().setContent(content);

        ButtonType btnConfirm = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnConfirm, ButtonType.CANCEL);
        Button confirmBtn = (Button) dialog.getDialogPane().lookupButton(btnConfirm);
        confirmBtn.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            if (pfPassword.getText().isBlank()) {
                lblError.setText("Password cannot be empty.");
                lblError.setVisible(true);
                event.consume();
            }
        });
        pfPassword.setOnAction(e -> confirmBtn.fire());
        dialog.setResultConverter(btn -> btn == btnConfirm ? pfPassword.getText() : null);

        Optional<String> result = dialog.showAndWait();
        if (result.isEmpty() || result.get().isBlank()) return false;

        String sql = "SELECT 1 FROM users WHERE role = 'admin' AND password = ? AND approved = true LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, result.get());
            if (ps.executeQuery().next()) return true;
        } catch (SQLException e) {
            showError("Auth Error", e.getMessage());
            return false;
        }

        Alert denied = new Alert(Alert.AlertType.ERROR);
        denied.setTitle("Access Denied");
        denied.setHeaderText("Incorrect Admin Password");
        denied.setContentText("The password you entered does not match any Admin account.");
        denied.showAndWait();
        return false;
    }

    private void showError(String header, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.show();
    }

    private void showDuplicateError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Duplicate Item");
        alert.setHeaderText("Item already exists");
        alert.setContentText(message);
        alert.show();
    }

    // ── Public API — called by order module ───────────────────────────────────

    public void triggerIngredientDeduction(String menuItemName, int quantity) {
        AsyncDataLoader.runVoid(
                () -> {
                    try { ingredientDao.deductStockForMenuItem(menuItemName, quantity); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> { AppCache.getInstance().invalidateIngredients(); loadIngredients(); },
                ex -> showError("Ingredient deduction failed", ex.getMessage())
        );
    }

    public void triggerPackagingDeduction(String menuItemName, int quantity) {
        AsyncDataLoader.runVoid(
                () -> {
                    try { packagingDao.deductStockForMenuItem(menuItemName, quantity); }
                    catch (SQLException e) { throw new RuntimeException(e); }
                },
                () -> { AppCache.getInstance().invalidatePackaging(); loadPackaging(); },
                ex -> showError("Packaging deduction failed", ex.getMessage())
        );
    }

    public void triggerDeduction(String menuItemName, int quantity) {
        triggerIngredientDeduction(menuItemName, quantity);
    }
}