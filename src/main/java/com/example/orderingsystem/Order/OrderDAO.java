package com.example.orderingsystem.Order;

import com.example.orderingsystem.Database.DatabaseConnection;
import javafx.collections.ObservableList;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO {

    // ── SAVE ORDER ────────────────────────────────────────────────────────────
    /**
     * Saves the order header + order details in a transaction.
     * Returns the new order ID, or -1 on failure.
     * Stock deduction is handled separately when the order is marked Complete.
     */
    public static int saveOrder(ObservableList<CartItem> cartItems, double totalAmount, String customerName) {
        String orderSql  = "INSERT INTO orders(customer_name, order_date, total_amount, status) VALUES(?, ?, ?, ?)";
        String detailSql = "INSERT INTO order_details(order_id, food_id, food_name, quantity, price, subtotal) VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            // 1. Insert order header
            int orderId;
            try (PreparedStatement stmt = conn.prepareStatement(orderSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, customerName);
                stmt.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
                stmt.setDouble(3, totalAmount);
                stmt.setString(4, "Pending");
                stmt.executeUpdate();

                ResultSet rs = stmt.getGeneratedKeys();
                if (rs.next()) {
                    orderId = rs.getInt(1);
                } else {
                    conn.rollback();
                    return -1;
                }
            }

            // 2. Insert order details
            try (PreparedStatement stmt = conn.prepareStatement(detailSql)) {
                for (CartItem item : cartItems) {
                    stmt.setInt(1, orderId);
                    stmt.setInt(2, item.getId());
                    stmt.setString(3, item.getName());
                    stmt.setInt(4, item.getQuantity());
                    stmt.setDouble(5, item.getPrice());
                    stmt.setDouble(6, item.getSubtotal());
                    stmt.addBatch();
                }
                stmt.executeBatch();
            }

            conn.commit();
            return orderId;

        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    // ── DEDUCT INVENTORY BY ORDER ID (called on Complete) ────────────────────
    /**
     * Called when the user presses "Complete" on the Orders Monitor.
     *
     * Joins entirely by INTEGER IDs — no text matching:
     *   order_details.food_id = menu_ingredients.food_id
     *   menu_ingredients.inventory_id = inventory.id
     *
     * This means spelling differences or capitalisation can NEVER cause
     * a silent failure — either the foreign key exists or it doesn't.
     */
    public static void deductInventoryByOrderId(int orderId) {
        String selectSql =
            "SELECT od.quantity        AS order_qty, " +
            "       mi.inventory_id, " +
            "       mi.quantity_required " +
            "FROM order_details od " +
            "JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
            "WHERE od.order_id = ?";

        String deductSql =
            "UPDATE inventory " +
            "SET quantity = GREATEST(0, quantity - ?) " +
            "WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement selectStmt = conn.prepareStatement(selectSql);
             PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {

            System.out.println("[DEDUCT] Connected to DB, querying ingredients for order " + orderId);
            selectStmt.setInt(1, orderId);
            ResultSet rs = selectStmt.executeQuery();

            int rowCount = 0;
            while (rs.next()) {
                rowCount++;
                int    orderQty         = rs.getInt("order_qty");
                int    inventoryId      = rs.getInt("inventory_id");
                double quantityRequired = rs.getDouble("quantity_required");
                double totalDeduct      = quantityRequired * orderQty;

                System.out.println("[DEDUCT] Row " + rowCount + ": inventory_id=" + inventoryId
                        + " qty_required=" + quantityRequired
                        + " order_qty=" + orderQty
                        + " total_deduct=" + totalDeduct);

                deductStmt.setDouble(1, totalDeduct);
                deductStmt.setInt(2, inventoryId);
                deductStmt.addBatch();
            }

            System.out.println("[DEDUCT] Total ingredient rows found: " + rowCount);

            if (rowCount == 0) {
                System.out.println("[DEDUCT] WARNING: No rows matched — nothing was deducted!");
            } else {
                int[] results = deductStmt.executeBatch();
                System.out.println("[DEDUCT] Batch executed. Rows updated: " + results.length);
                for (int i = 0; i < results.length; i++) {
                    System.out.println("[DEDUCT]   batch[" + i + "] = " + results[i]);
                }
            }

        } catch (Exception e) {
            System.out.println("[DEDUCT] EXCEPTION: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ── LOW STOCK WARNINGS BY ORDER ID ───────────────────────────────────────
    /**
     * Returns names of ingredients that are at or below their low_stock_threshold
     * after an order is completed. Joins by integer IDs only.
     */
    public static List<String> getLowStockWarningsByOrderId(int orderId) {
        List<String> warnings = new ArrayList<>();

        String sql =
            "SELECT DISTINCT i.ingredient_name " +
            "FROM inventory i " +
            "JOIN menu_ingredients mi ON mi.inventory_id = i.id " +
            "JOIN order_details od    ON od.food_id = mi.food_id " +
            "WHERE od.order_id = ? " +
            "  AND i.quantity <= i.low_stock_threshold";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, orderId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                warnings.add(rs.getString("ingredient_name"));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return warnings;
    }

    // ── GET ALL ORDERS ────────────────────────────────────────────────────────
    public static List<Order> getAllOrders() {
        List<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders ORDER BY order_date DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                orders.add(new Order(
                        rs.getInt("id"),
                        rs.getString("customer_name"),
                        rs.getTimestamp("order_date").toLocalDateTime(),
                        rs.getDouble("total_amount"),
                        rs.getString("status")
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return orders;
    }

    // ── GET ORDER DETAILS ─────────────────────────────────────────────────────
    public static List<OrderDetail> getOrderDetails(int orderId) {
        List<OrderDetail> details = new ArrayList<>();
        String sql = "SELECT * FROM order_details WHERE order_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, orderId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                details.add(new OrderDetail(
                        orderId,
                        rs.getInt("food_id"),
                        rs.getString("food_name"),
                        rs.getInt("quantity"),
                        rs.getDouble("price")
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return details;
    }

    // ── UPDATE STATUS ─────────────────────────────────────────────────────────
    public static void updateOrderStatus(int orderId, String status) {
        String sql = "UPDATE orders SET status = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status);
            stmt.setInt(2, orderId);
            stmt.executeUpdate();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── DELETE ORDER ──────────────────────────────────────────────────────────
    public static void deleteOrder(int orderId) {
        String sql = "DELETE FROM orders WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, orderId);
            stmt.executeUpdate();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
