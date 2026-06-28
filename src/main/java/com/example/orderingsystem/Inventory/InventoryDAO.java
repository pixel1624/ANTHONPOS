package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class InventoryDAO {

    // ── READ ALL ──────────────────────────────────────────────────────────────

    public List<Ingredient> getAllIngredients() throws SQLException {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT i.id, i.ingredient_name, i.quantity, i.unit, i.price, " +
                "       COALESCE(i.price_quantity, 1) AS price_quantity, " +
                "       i.low_stock_threshold, COALESCE(c.name, '') AS category " +
                "FROM inventory i " +
                "LEFT JOIN ingredient_categories c ON c.id = i.category_id " +
                "ORDER BY i.ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"),
                        rs.getString("ingredient_name"),
                        rs.getDouble("quantity"),
                        rs.getString("unit"),
                        rs.getDouble("price"),
                        rs.getDouble("price_quantity"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        }
        return list;
    }

    // ── Duplicate check ───────────────────────────────────────────────────────

    /**
     * Returns true if another row (excluding {@code excludeId}) already has this
     * name (case-insensitive) in the inventory table.
     *
     * @param name      name to check
     * @param excludeId id to exclude from the check (pass -1 for add operations)
     */
    private boolean nameExists(String name, int excludeId) throws SQLException {
        String sql = "SELECT 1 FROM inventory WHERE LOWER(ingredient_name) = LOWER(?) AND id <> ? LIMIT 1";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, excludeId);
            return ps.executeQuery().next();
        }
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    public void addIngredient(Ingredient i, Integer categoryId) throws SQLException, DuplicateNameException {
        if (nameExists(i.getName(), -1))
            throw new DuplicateNameException("An ingredient named \"" + i.getName() + "\" already exists.");
        String sql = "INSERT INTO inventory " +
                "(ingredient_name, quantity, unit, price, price_quantity, low_stock_threshold, category_id) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, i.getName());
            ps.setDouble(2, i.getQuantity());
            ps.setString(3, i.getUnit());
            ps.setDouble(4, i.getPrice());
            ps.setDouble(5, i.getPriceQuantity());
            ps.setDouble(6, i.getLowStockThreshold());
            if (categoryId != null) ps.setInt(7, categoryId);
            else                    ps.setNull(7, Types.INTEGER);
            ps.executeUpdate();
        }
    }

    /** Legacy overload — no category. */
    public void addIngredient(Ingredient i) throws SQLException, DuplicateNameException {
        addIngredient(i, null);
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    /**
     * Updates the ingredient in inventory, then propagates the name change to
     * food_ingredients and menu_ingredients so recipe costing stays in sync automatically.
     */
    public void updateIngredient(Ingredient i, Integer categoryId) throws SQLException, DuplicateNameException {
        // 1. Reject if another ingredient already has this name
        if (nameExists(i.getName(), i.getId()))
            throw new DuplicateNameException("An ingredient named \"" + i.getName() + "\" already exists.");

        // 2. Get old name before updating (needed for propagation)
        String oldName = getIngredientNameById(i.getId());

        // 2. Update inventory
        String sql = "UPDATE inventory SET ingredient_name=?, quantity=?, unit=?, " +
                "price=?, price_quantity=?, low_stock_threshold=?, category_id=? WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, i.getName());
            ps.setDouble(2, i.getQuantity());
            ps.setString(3, i.getUnit());
            ps.setDouble(4, i.getPrice());
            ps.setDouble(5, i.getPriceQuantity());
            ps.setDouble(6, i.getLowStockThreshold());
            if (categoryId != null) ps.setInt(7, categoryId);
            else                    ps.setNull(7, Types.INTEGER);
            ps.setInt(8, i.getId());
            ps.executeUpdate();
        }

        // 3. Propagate name change to food_ingredients and menu_ingredients
        if (oldName != null && !oldName.equals(i.getName())) {
            propagateInventoryRename(i.getId(), i.getName());
        }
    }

    /** Legacy overload — keeps category unchanged (sets to NULL). */
    public void updateIngredient(Ingredient i) throws SQLException, DuplicateNameException {
        updateIngredient(i, null);
    }

    /**
     * Gets the current name stored in inventory for the given id.
     */
    private String getIngredientNameById(int inventoryId) {
        String sql = "SELECT ingredient_name FROM inventory WHERE id = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, inventoryId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("ingredient_name");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Fetches price and price_quantity for a given inventory id.
     * Returns [price, priceQuantity] — defaults to [0.0, 1.0] on error.
     */
    public double[] getPriceRatio(int inventoryId) {
        String sql = "SELECT price, COALESCE(price_quantity, 1) AS price_quantity FROM inventory WHERE id = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, inventoryId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new double[]{ rs.getDouble("price"), rs.getDouble("price_quantity") };
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new double[]{ 0.0, 1.0 };
    }

    /**
     * When an inventory ingredient is renamed, this propagates the new name to:
     * - food_ingredients.name (recipe costing display)
     * - menu_ingredients.menu_item_name (deduction tracking)
     *
     * Both are matched by inventory_id (via menu_ingredients) for reliability.
     */
    private void propagateInventoryRename(int inventoryId, String newName) {
        String updateMi = "UPDATE menu_ingredients SET menu_item_name = ? WHERE inventory_id = ?";

        String updateFiByInventory =
                "UPDATE food_ingredients SET name = ? " +
                        "WHERE food_id IN (SELECT food_id FROM menu_ingredients WHERE inventory_id = ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(updateMi)) {
                ps.setString(1, newName);
                ps.setInt(2, inventoryId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(updateFiByInventory)) {
                ps.setString(1, newName);
                ps.setInt(2, inventoryId);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    public void deleteIngredient(int id) throws SQLException {
        String sql = "DELETE FROM inventory WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // ── LOW STOCK ─────────────────────────────────────────────────────────────

    public List<Ingredient> getLowStockIngredients() throws SQLException {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT i.id, i.ingredient_name, i.quantity, i.unit, i.price, " +
                "       COALESCE(i.price_quantity, 1) AS price_quantity, " +
                "       i.low_stock_threshold, COALESCE(c.name, '') AS category " +
                "FROM inventory i " +
                "LEFT JOIN ingredient_categories c ON c.id = i.category_id " +
                "WHERE i.quantity <= i.low_stock_threshold " +
                "ORDER BY i.ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"), rs.getString("ingredient_name"),
                        rs.getDouble("quantity"), rs.getString("unit"),
                        rs.getDouble("price"), rs.getDouble("price_quantity"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        }
        return list;
    }

    public List<String> getLowStockIngredientsForMenuItems(List<String> menuItemNames) throws SQLException {
        if (menuItemNames == null || menuItemNames.isEmpty()) return new ArrayList<>();
        String placeholders = menuItemNames.stream()
                .map(n -> "LOWER(?)")
                .collect(java.util.stream.Collectors.joining(", "));
        String sql = "SELECT DISTINCT i.ingredient_name " +
                "FROM inventory i " +
                "JOIN menu_ingredients mi ON mi.inventory_id = i.id " +
                "WHERE LOWER(mi.menu_item_name) IN (" + placeholders + ") " +
                "  AND i.quantity <= i.low_stock_threshold " +
                "ORDER BY i.ingredient_name";
        List<String> lowStockNames = new ArrayList<>();
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < menuItemNames.size(); i++)
                ps.setString(i + 1, menuItemNames.get(i).toLowerCase());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) lowStockNames.add(rs.getString("ingredient_name"));
        }
        return lowStockNames;
    }

    // ── DEDUCT ────────────────────────────────────────────────────────────────

    /**
     * Deducts stock using inventory_id directly (not name matching).
     */
    public void deductStockForMenuItem(String menuItemName, int quantitySold) throws SQLException {
        String lookupSql = "SELECT mi.inventory_id, mi.quantity_required " +
                "FROM menu_ingredients mi " +
                "WHERE LOWER(mi.menu_item_name) = LOWER(?)";
        String deductSql = "UPDATE inventory SET quantity = quantity - ? WHERE id = ?";

        try (Connection conn          = DatabaseConnection.getConnection();
             PreparedStatement lookup = conn.prepareStatement(lookupSql);
             PreparedStatement deduct = conn.prepareStatement(deductSql)) {
            lookup.setString(1, menuItemName);
            ResultSet rs = lookup.executeQuery();
            while (rs.next()) {
                double amountToDeduct = rs.getDouble("quantity_required") * quantitySold;
                int    inventoryId    = rs.getInt("inventory_id");
                deduct.setDouble(1, amountToDeduct);
                deduct.setInt(2, inventoryId);
                deduct.executeUpdate();
            }
        }
    }

    /**
     * Deducts stock using food_id directly (most reliable — used when food_id is known).
     */
    public void deductStockForFoodId(int foodId, int quantitySold) throws SQLException {
        String lookupSql = "SELECT inventory_id, quantity_required FROM menu_ingredients WHERE food_id = ?";
        String deductSql = "UPDATE inventory SET quantity = quantity - ? WHERE id = ?";

        try (Connection conn          = DatabaseConnection.getConnection();
             PreparedStatement lookup = conn.prepareStatement(lookupSql);
             PreparedStatement deduct = conn.prepareStatement(deductSql)) {
            lookup.setInt(1, foodId);
            ResultSet rs = lookup.executeQuery();
            while (rs.next()) {
                double amountToDeduct = rs.getDouble("quantity_required") * quantitySold;
                int    inventoryId    = rs.getInt("inventory_id");
                deduct.setDouble(1, amountToDeduct);
                deduct.setInt(2, inventoryId);
                deduct.executeUpdate();
            }
        }
    }
}
