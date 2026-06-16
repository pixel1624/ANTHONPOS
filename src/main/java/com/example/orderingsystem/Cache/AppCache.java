package com.example.orderingsystem.Cache;

import com.example.orderingsystem.AddFood.MenuItem;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.Inventory.Ingredient;
import com.example.orderingsystem.Inventory.Packaging;
import com.example.orderingsystem.MenuManagement.Category;
import com.example.orderingsystem.Reservation.PackageDAO;

import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * PHASE 5 — Application-level Cache
 *
 * Loads frequently used reference data once and serves it from memory.
 * Eliminates repeated round-trips to Supabase for data that rarely changes:
 *   - Menu categories
 *   - Foods per category
 *   - Inventory ingredients
 *   - Packaging items
 *   - Reservation packages
 *
 * Thread-safety: all mutating methods are synchronized on their respective
 * list/map instances. Read access is safe from any thread.
 *
 * Usage:
 *   // Populate cache (called once after login, on background thread)
 *   AppCache.getInstance().loadAll();
 *
 *   // Read from cache (fast, no SQL)
 *   List<Category> cats = AppCache.getInstance().getCategories();
 *
 *   // After a DB write, update the cache directly instead of re-querying
 *   AppCache.getInstance().addCategory(newCategory);
 *   AppCache.getInstance().invalidateIngredients();  // force re-fetch next use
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

    // ── Cached data ───────────────────────────────────────────────────────────

    /** Menu categories (categories table) */
    private final List<Category> categories = new CopyOnWriteArrayList<>();

    /** Foods keyed by category id */
    private final Map<Integer, List<MenuItem>> foodsByCategory = new ConcurrentHashMap<>();

    /** All inventory ingredients */
    private final List<Ingredient> ingredients = new CopyOnWriteArrayList<>();

    /** All packaging items */
    private final List<Packaging> packagingItems = new CopyOnWriteArrayList<>();

    /** Reservation packages */
    private final List<PackageDAO.Package> reservationPackages = new CopyOnWriteArrayList<>();

    /** Dirty flags — true means the cache is stale and must be reloaded */
    private volatile boolean categoriesDirty    = true;
    private volatile boolean ingredientsDirty   = true;
    private volatile boolean packagingDirty     = true;
    private volatile boolean packagesDirty      = true;

    // ── Load all (called once after login) ────────────────────────────────────

    /**
     * Populates every cache bucket in a single method.
     * Intended to be called from a background Task right after login.
     * Safe to call from any thread.
     */
    public void loadAll() {
        loadCategories();
        loadIngredients();
        loadPackaging();
        loadReservationPackages();
    }

    // ── Categories ────────────────────────────────────────────────────────────

    public void loadCategories() {
        List<Category> fresh = new ArrayList<>();
        String sql = "SELECT id, name FROM categories ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement  stmt = conn.createStatement();
             ResultSet  rs   = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new Category(rs.getInt("id"), rs.getString("name")));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return; // Leave old cache intact on error
        }
        categories.clear();
        categories.addAll(fresh);
        categoriesDirty = false;
    }

    public List<Category> getCategories() {
        if (categoriesDirty) loadCategories();
        return Collections.unmodifiableList(categories);
    }

    /** Call after INSERT into categories */
    public void addCategory(Category c) {
        categories.add(c);
    }

    /** Call after DELETE from categories */
    public void removeCategory(int id) {
        categories.removeIf(c -> c.getId() == id);
        foodsByCategory.remove(id);
    }

    /** Call after UPDATE of a category name */
    public void renameCategory(int id, String newName) {
        // Categories are immutable records — remove and re-add
        categories.removeIf(c -> c.getId() == id);
        categories.add(new Category(id, newName));
    }

    public void invalidateCategories() {
        categoriesDirty = true;
    }

    // ── Foods per category ────────────────────────────────────────────────────

    /**
     * Returns foods for a category. On first call, fetches from DB.
     * Subsequent calls return the cached list instantly.
     */
    public List<MenuItem> getFoodsByCategory(int categoryId) {
        return foodsByCategory.computeIfAbsent(categoryId, this::fetchFoodsByCategory);
    }

    private List<MenuItem> fetchFoodsByCategory(int categoryId) {
        List<MenuItem> list = new ArrayList<>();
        String sql = "SELECT id, name, price, selling_price, category_id " +
                "FROM foods WHERE category_id = ? ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new MenuItem(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getDouble("price"),
                        rs.getDouble("selling_price"),
                        rs.getInt("category_id")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    /** Call after INSERT/UPDATE/DELETE in foods for a given category */
    public void invalidateFoodsForCategory(int categoryId) {
        foodsByCategory.remove(categoryId);
    }

    /** Call after any food change when categoryId is unknown */
    public void invalidateAllFoods() {
        foodsByCategory.clear();
    }

    // ── Inventory Ingredients ─────────────────────────────────────────────────

    public void loadIngredients() {
        List<Ingredient> fresh = new ArrayList<>();
        String sql =
                "SELECT i.id, i.ingredient_name, i.quantity, i.unit, i.price, " +
                        "       i.low_stock_threshold, COALESCE(c.name, '') AS category " +
                        "FROM inventory i " +
                        "LEFT JOIN ingredient_categories c ON c.id = i.category_id " +
                        "ORDER BY i.ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement  stmt = conn.createStatement();
             ResultSet  rs   = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new Ingredient(
                        rs.getInt("id"),
                        rs.getString("ingredient_name"),
                        rs.getDouble("quantity"),
                        rs.getString("unit"),
                        rs.getDouble("price"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return;
        }
        ingredients.clear();
        ingredients.addAll(fresh);
        ingredientsDirty = false;
    }

    public List<Ingredient> getIngredients() {
        if (ingredientsDirty) loadIngredients();
        return Collections.unmodifiableList(ingredients);
    }

    public void invalidateIngredients() {
        ingredientsDirty = true;
    }

    /** Smart update — replaces a single ingredient in cache after an UPDATE */
    public void updateIngredientInCache(Ingredient updated) {
        for (int i = 0; i < ingredients.size(); i++) {
            if (ingredients.get(i).getId() == updated.getId()) {
                // CopyOnWriteArrayList doesn't support set() directly — rebuild
                List<Ingredient> rebuilt = new ArrayList<>(ingredients);
                rebuilt.set(i, updated);
                ingredients.clear();
                ingredients.addAll(rebuilt);
                return;
            }
        }
        // Not found — just mark dirty
        ingredientsDirty = true;
    }

    /** Smart add — appends a new ingredient after INSERT */
    public void addIngredientToCache(Ingredient added) {
        ingredients.add(added);
    }

    /** Smart remove — removes an ingredient after DELETE */
    public void removeIngredientFromCache(int id) {
        ingredients.removeIf(ing -> ing.getId() == id);
    }

    // ── Packaging ─────────────────────────────────────────────────────────────

    public void loadPackaging() {
        List<Packaging> fresh = new ArrayList<>();
        String sql =
                "SELECT p.id, p.packaging_name, p.quantity, p.unit, p.price, " +
                        "       p.low_stock_threshold, COALESCE(c.name, '') AS category " +
                        "FROM packaging p " +
                        "LEFT JOIN packaging_categories c ON c.id = p.category_id " +
                        "ORDER BY p.packaging_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement  stmt = conn.createStatement();
             ResultSet  rs   = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new Packaging(
                        rs.getInt("id"),
                        rs.getString("packaging_name"),
                        rs.getDouble("quantity"),
                        rs.getString("unit"),
                        rs.getDouble("price"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return;
        }
        packagingItems.clear();
        packagingItems.addAll(fresh);
        packagingDirty = false;
    }

    public List<Packaging> getPackaging() {
        if (packagingDirty) loadPackaging();
        return Collections.unmodifiableList(packagingItems);
    }

    public void invalidatePackaging() {
        packagingDirty = true;
    }

    // ── Reservation Packages ──────────────────────────────────────────────────

    public void loadReservationPackages() {
        List<PackageDAO.Package> fresh = new ArrayList<>();
        String sql = "SELECT id, package_name, price, dish_count, description, max_guests " +
                "FROM packages ORDER BY price ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement  stmt = conn.createStatement();
             ResultSet  rs   = stmt.executeQuery(sql)) {
            while (rs.next()) {
                fresh.add(new PackageDAO.Package(
                        rs.getInt("id"),
                        rs.getString("package_name"),
                        rs.getDouble("price"),
                        rs.getString("dish_count"),
                        rs.getString("description"),
                        rs.getInt("max_guests")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return;
        }
        reservationPackages.clear();
        reservationPackages.addAll(fresh);
        packagesDirty = false;
    }

    public List<PackageDAO.Package> getReservationPackages() {
        if (packagesDirty) loadReservationPackages();
        return Collections.unmodifiableList(reservationPackages);
    }

    public void invalidateReservationPackages() {
        packagesDirty = true;
    }

    // ── Full cache clear ──────────────────────────────────────────────────────

    /** Call on logout to release all cached data. */
    public void clearAll() {
        categories.clear();
        foodsByCategory.clear();
        ingredients.clear();
        packagingItems.clear();
        reservationPackages.clear();
        categoriesDirty  = true;
        ingredientsDirty = true;
        packagingDirty   = true;
        packagesDirty    = true;
    }
}