package com.example.orderingsystem.Cache;

import com.example.orderingsystem.AddFood.MenuItem;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Inventory.Ingredient;
import com.example.orderingsystem.Inventory.Packaging;
import com.example.orderingsystem.MenuManagement.Category;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Reservation.PackageDAO;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PHASE 2 — Shared Cache with ObservableLists
 *
 * All ObservableLists are JavaFX ObservableLists backed by this cache.
 * Controllers bind their TableViews/ListViews directly to these lists.
 * When the cache is updated (by background refresh or Realtime events),
 * the UI updates automatically with zero extra code in the controller.
 *
 * Thread safety rule:
 *   - All mutations to ObservableLists MUST happen on the JavaFX thread.
 *   - Background threads call Platform.runLater() before modifying lists.
 *   - Read access is safe from any thread (JavaFX ObservableList is readable
 *     from non-FX threads, though listeners fire on the thread that mutates).
 *
 * Naming convention (both names are valid and do the same thing):
 *   loadX()      — alias for refreshX(); used by StartupService & InventoryController
 *   refreshX()   — fetches from DB and updates the ObservableList
 *   invalidateX()— clears the in-memory list so the next getX() triggers a reload
 */
public class AppCache {

    // ── Singleton ─────────────────────────────────────────────────────────────

    private static volatile AppCache instance;

    public static AppCache getInstance() {
        if (instance == null) {
            synchronized (AppCache.class) {
                if (instance == null) instance = new AppCache();
            }
        }
        return instance;
    }

    private AppCache() {}

    // ═════════════════════════════════════════════════════════════════════════
    // Observable Lists (FX thread — bind directly to TableViews)
    // ═════════════════════════════════════════════════════════════════════════

    private final ObservableList<Order>        orders              = FXCollections.observableArrayList();
    private final ObservableList<Order>        activeOrders        = FXCollections.observableArrayList();
    private final ObservableList<Category>     categories          = FXCollections.observableArrayList();
    private final ObservableList<Ingredient>   ingredients         = FXCollections.observableArrayList();
    private final ObservableList<Packaging>    packagingItems      = FXCollections.observableArrayList();
    private final ObservableList<PackageDAO.Package> reservationPackages = FXCollections.observableArrayList();
    private final Map<Integer, ObservableList<MenuItem>> foodsByCategory = new ConcurrentHashMap<>();

    // ═════════════════════════════════════════════════════════════════════════
    // Public Getters
    // ═════════════════════════════════════════════════════════════════════════

    public ObservableList<Order>   getOrders()         { return orders; }
    public ObservableList<Order>   getActiveOrders()   { return activeOrders; }
    public ObservableList<Category> getCategories()    { return categories; }
    public ObservableList<Ingredient> getIngredients() { return ingredients; }
    public ObservableList<Packaging>  getPackaging()   { return packagingItems; }
    public ObservableList<PackageDAO.Package> getReservationPackages() { return reservationPackages; }

    public ObservableList<MenuItem> getFoodsForCategory(int categoryId) {
        return foodsByCategory.computeIfAbsent(categoryId, k -> FXCollections.observableArrayList());
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Orders
    // ═════════════════════════════════════════════════════════════════════════

    /** Alias for refreshOrders() — used by StartupService. */
    public void loadOrders() { refreshOrders(); }

    public void refreshOrders() {
        List<Order> fresh       = fetchOrders();
        List<Order> activeFresh = fetchActiveOrders();
        runOnFx(() -> {
            setAll(orders, fresh);
            setAll(activeOrders, activeFresh);
        });
    }

    private List<Order> fetchOrders() {
        List<Order> list = new ArrayList<>();
        String sql = "SELECT id, customer_name, order_date, total_amount, status, notes, " +
                "payment_method, gcash_reference, amount_received, change_amount, " +
                "phone_number, location, delivery_time, delivered " +
                "FROM orders ORDER BY order_date DESC LIMIT 500";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(mapOrder(rs));
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    private List<Order> fetchActiveOrders() {
        List<Order> list = new ArrayList<>();
        String sql = "SELECT id, customer_name, order_date, total_amount, status, notes, " +
                "payment_method, gcash_reference, amount_received, change_amount, " +
                "phone_number, location, delivery_time, delivered " +
                "FROM orders WHERE status = 'Pending' OR DATE(order_date) = CURRENT_DATE " +
                "ORDER BY order_date DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(mapOrder(rs));
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    private Order mapOrder(ResultSet rs) throws SQLException {
        return new Order(
                rs.getInt("id"),
                rs.getString("customer_name"),
                rs.getTimestamp("order_date").toLocalDateTime(),
                rs.getDouble("total_amount"),
                rs.getString("status"),
                rs.getString("notes"),
                rs.getString("payment_method"),
                rs.getString("gcash_reference"),
                rs.getDouble("amount_received"),
                rs.getDouble("change_amount"),
                rs.getString("phone_number"),
                rs.getString("location"),
                rs.getString("delivery_time"),
                rs.getBoolean("delivered")
        );
    }

    public void updateOrderStatusInCache(int orderId, String newStatus) {
        runOnFx(() -> {
            updateStatusInList(orders, orderId, newStatus);
            updateStatusInList(activeOrders, orderId, newStatus);
        });
    }
    public void updateOrderDeliveredInCache(int orderId, boolean delivered) {
        activeOrders.stream()
                .filter(o -> o.getId() == orderId)
                .findFirst()
                .ifPresent(o -> o.setDelivered(delivered));
    }

    public void removeOrderFromCache(int orderId) {
        activeOrders.removeIf(o -> o.getId() == orderId);
    }

    private void updateStatusInList(ObservableList<Order> list, int orderId, String newStatus) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId() == orderId) {
                list.get(i).setStatus(newStatus);
                list.set(i, list.get(i));
                return;
            }
        }
    }


    // ═════════════════════════════════════════════════════════════════════════
    // Categories
    // ═════════════════════════════════════════════════════════════════════════

    /** Alias for refreshCategories() — used by StartupService. */
    public void loadCategories() { refreshCategories(); }

    public void refreshCategories() {
        List<Category> fresh = new ArrayList<>();
        String sql = "SELECT id, name FROM categories ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next())
                fresh.add(new Category(rs.getInt("id"), rs.getString("name")));
        } catch (SQLException e) { e.printStackTrace(); return; }
        List<Category> finalFresh = fresh;
        runOnFx(() -> setAll(categories, finalFresh));
    }

    public void addCategoryToCache(Category c)      { runOnFx(() -> categories.add(c)); }
    public void removeCategoryFromCache(int id)     { runOnFx(() -> categories.removeIf(c -> c.getId() == id)); }
    public void invalidateFoodsForCategory(int id)  {
        runOnFx(() -> { ObservableList<MenuItem> l = foodsByCategory.get(id); if (l != null) l.clear(); });
    }
    public void invalidateAllFoods() { runOnFx(() -> foodsByCategory.values().forEach(ObservableList::clear)); }

    // ═════════════════════════════════════════════════════════════════════════
    // Foods per category
    // ═════════════════════════════════════════════════════════════════════════

    public void refreshFoodsForCategory(int categoryId) {
        List<MenuItem> fresh = new ArrayList<>();
        String sql = "SELECT id, name, price, selling_price, category_id " +
                "FROM foods WHERE category_id = ? ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                fresh.add(new MenuItem(
                        rs.getInt("id"), rs.getString("name"),
                        rs.getDouble("price"), rs.getDouble("selling_price"),
                        rs.getInt("category_id")
                ));
            }
        } catch (SQLException e) { e.printStackTrace(); return; }
        List<MenuItem> finalFresh = fresh;
        runOnFx(() -> setAll(getFoodsForCategory(categoryId), finalFresh));
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Ingredients
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Alias for refreshIngredients() — used by StartupService and InventoryController.
     * Clears the "dirty" state and re-fetches from DB.
     */
    public void loadIngredients() { refreshIngredients(); }

    /**
     * Marks the ingredient cache as dirty (clears it) so the next
     * loadIngredients() / refreshIngredients() forces a DB fetch.
     * Used by InventoryController after add/delete operations.
     */
    public void invalidateIngredients() {
        runOnFx(() -> ingredients.clear());
    }

    public void refreshIngredients() {
        List<Ingredient> fresh = new ArrayList<>();
        String sql =
                "SELECT i.id, i.ingredient_name, i.quantity, i.unit, i.price, " +
                        "       COALESCE(i.price_quantity, 1) AS price_quantity, " +
                        "       i.low_stock_threshold, COALESCE(c.name, '') AS category " +
                        "FROM inventory i " +
                        "LEFT JOIN ingredient_categories c ON c.id = i.category_id " +
                        "ORDER BY i.ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new Ingredient(
                        rs.getInt("id"), rs.getString("ingredient_name"),
                        rs.getDouble("quantity"), rs.getString("unit"),
                        rs.getDouble("price"), rs.getDouble("price_quantity"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        } catch (SQLException e) { e.printStackTrace(); return; }
        List<Ingredient> finalFresh = fresh;
        runOnFx(() -> setAll(ingredients, finalFresh));
    }

    public void addIngredientToCache(Ingredient i)  { runOnFx(() -> ingredients.add(i)); }
    public void removeIngredientFromCache(int id)   { runOnFx(() -> ingredients.removeIf(ing -> ing.getId() == id)); }

    public void updateIngredientInCache(Ingredient updated) {
        runOnFx(() -> {
            for (int i = 0; i < ingredients.size(); i++) {
                if (ingredients.get(i).getId() == updated.getId()) {
                    ingredients.set(i, updated);
                    return;
                }
            }
            ingredients.add(updated); // fallback: add if not found
        });
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Packaging
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Alias for refreshPackaging() — used by StartupService and InventoryController.
     */
    public void loadPackaging() { refreshPackaging(); }

    /**
     * Marks the packaging cache as dirty (clears it) so the next
     * loadPackaging() / refreshPackaging() forces a DB fetch.
     * Used by InventoryController after add/edit/delete operations.
     */
    public void invalidatePackaging() {
        runOnFx(() -> packagingItems.clear());
    }

    public void refreshPackaging() {
        List<Packaging> fresh = new ArrayList<>();
        String sql =
                "SELECT p.id, p.packaging_name, p.quantity, p.unit, p.price, " +
                        "       COALESCE(p.price_quantity, 1) AS price_quantity, " +
                        "       p.low_stock_threshold, COALESCE(c.name, '') AS category " +
                        "FROM packaging p " +
                        "LEFT JOIN packaging_categories c ON c.id = p.category_id " +
                        "ORDER BY p.packaging_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new Packaging(
                        rs.getInt("id"), rs.getString("packaging_name"),
                        rs.getDouble("quantity"), rs.getString("unit"),
                        rs.getDouble("price"), rs.getDouble("price_quantity"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        } catch (SQLException e) { e.printStackTrace(); return; }
        List<Packaging> finalFresh = fresh;
        runOnFx(() -> setAll(packagingItems, finalFresh));
    }

    public void updatePackagingInCache(Packaging updated) {
        runOnFx(() -> {
            for (int i = 0; i < packagingItems.size(); i++) {
                if (packagingItems.get(i).getId() == updated.getId()) {
                    packagingItems.set(i, updated);
                    return;
                }
            }
        });
    }

    public void removePackagingFromCache(int id) { runOnFx(() -> packagingItems.removeIf(p -> p.getId() == id)); }

    // ═════════════════════════════════════════════════════════════════════════
    // Reservation Packages
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Alias for refreshReservationPackages() — used by StartupService.
     */
    public void loadReservationPackages() { refreshReservationPackages(); }

    public void refreshReservationPackages() {
        List<PackageDAO.Package> fresh = new ArrayList<>();
        String sql = "SELECT id, package_name, price, dish_count, description, max_guests " +
                "FROM packages ORDER BY price ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new PackageDAO.Package(
                        rs.getInt("id"), rs.getString("package_name"),
                        rs.getDouble("price"), rs.getString("dish_count"),
                        rs.getString("description"), rs.getInt("max_guests")
                ));
            }
        } catch (SQLException e) { e.printStackTrace(); return; }
        List<PackageDAO.Package> finalFresh = fresh;
        runOnFx(() -> setAll(reservationPackages, finalFresh));
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Bulk operations
    // ═════════════════════════════════════════════════════════════════════════

    /** Load / refresh everything — called once after login. */
    public void loadAll() {
        refreshCategories();
        refreshIngredients();
        refreshPackaging();
        refreshReservationPackages();
        refreshOrders();
    }

    /** Clear all cached data — called on logout. */
    public void clearAll() {
        runOnFx(() -> {
            orders.clear();
            activeOrders.clear();
            categories.clear();
            ingredients.clear();
            packagingItems.clear();
            reservationPackages.clear();
            foodsByCategory.clear();
        });
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Utilities
    // ═════════════════════════════════════════════════════════════════════════

    private static <T> void setAll(ObservableList<T> list, List<T> newItems) {
        list.setAll(newItems);
    }

    private static void runOnFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}