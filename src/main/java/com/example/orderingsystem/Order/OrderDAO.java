package com.example.orderingsystem.Order;

import com.example.orderingsystem.Database.DatabaseConnection;
import javafx.collections.ObservableList;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO {

    private static final DateTimeFormatter INVOICE_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd");

    /**
     * Builds an invoice number in the format INV-YYYYMMDD-0000,
     * where the numeric part is the Order ID, zero-padded to 4 digits.
     * Same order id will always produce the same invoice number.
     */
    public static String generateInvoiceNumber(int orderId, LocalDateTime orderDateTime) {
        return "INV-" + orderDateTime.format(INVOICE_DATE_FMT) + "-" + String.format("%04d", orderId);
    }

    // ── SAVE ORDER ────────────────────────────────────────────────────────────
    public static int saveOrder(ObservableList<CartItem> cartItems, double totalAmount,
                                String customerName, String notes,
                                String paymentMethod, String gcashReference,
                                double amountReceived, double changeAmount,
                                String phoneNumber, String location, String deliveryTime) {

        String orderSql =
                "INSERT INTO orders(customer_name, order_date, total_amount, status, notes, " +
                        "payment_method, gcash_reference, amount_received, change_amount, " +
                        "phone_number, location, delivery_time, delivered) " +
                        "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)";

        String detailSql =
                "INSERT INTO order_details(order_id, food_id, food_name, quantity, price, subtotal) " +
                        "VALUES (?,?,?,?,?,?)";

        String packagingSql =
                "INSERT INTO order_packaging(order_id, packaging_id, quantity) VALUES (?,?,?)";

        String invoiceSql =
                "UPDATE orders SET invoice_number = ? WHERE id = ?";

        LocalDateTime orderDateTime = LocalDateTime.now();

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            int orderId;

            try (PreparedStatement stmt = conn.prepareStatement(orderSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, customerName);
                stmt.setTimestamp(2, Timestamp.valueOf(orderDateTime));
                stmt.setDouble(3, totalAmount);
                stmt.setString(4, "Pending");
                stmt.setString(5, (notes == null || notes.isEmpty()) ? null : notes);
                stmt.setString(6, (paymentMethod == null || paymentMethod.isEmpty()) ? "Cash" : paymentMethod);
                stmt.setString(7, (gcashReference == null || gcashReference.isEmpty()) ? null : gcashReference);
                stmt.setDouble(8, amountReceived);
                stmt.setDouble(9, changeAmount);
                stmt.setString(10, (phoneNumber == null || phoneNumber.isEmpty()) ? null : phoneNumber);
                stmt.setString(11, (location == null || location.isEmpty()) ? null : location);
                stmt.setString(12, (deliveryTime == null || deliveryTime.isEmpty()) ? null : deliveryTime);
                stmt.setBoolean(13, false);
                stmt.executeUpdate();

                ResultSet rs = stmt.getGeneratedKeys();
                if (rs.next()) orderId = rs.getInt(1);
                else { conn.rollback(); return -1; }
            }

            // Now that we know the generated Order ID, build and store the invoice number
            try (PreparedStatement stmt = conn.prepareStatement(invoiceSql)) {
                String invoiceNumber = generateInvoiceNumber(orderId, orderDateTime);
                stmt.setString(1, invoiceNumber);
                stmt.setInt(2, orderId);
                stmt.executeUpdate();
            }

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

            try (PreparedStatement stmt = conn.prepareStatement(packagingSql)) {
                boolean hasBatch = false;
                for (CartItem item : cartItems) {
                    if (!item.hasPackaging()) continue;
                    for (SelectedPackaging sp : item.getSelectedPackaging()) {
                        stmt.setInt(1, orderId);
                        stmt.setInt(2, sp.getId());
                        stmt.setDouble(3, sp.getQuantity() * item.getQuantity());
                        stmt.addBatch();
                        hasBatch = true;
                    }
                }
                if (hasBatch) stmt.executeBatch();
            }

            conn.commit();
            return orderId;

        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    // ── GET INVOICE NUMBER ────────────────────────────────────────────────────
    public static String getInvoiceNumber(int orderId) {
        String sql = "SELECT invoice_number FROM orders WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, orderId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getString("invoice_number");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    // ── MARK DELIVERED ────────────────────────────────────────────────────────
    public static void markDelivered(int orderId) {
        String sql = "UPDATE orders SET delivered = TRUE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, orderId);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── GET ALL ORDERS ────────────────────────────────────────────────────────
    public static List<Order> getAllOrders() {
        List<Order> orders = new ArrayList<>();
        String sql =
                "SELECT id, customer_name, order_date, total_amount, status, notes, " +
                        "payment_method, gcash_reference, amount_received, change_amount, " +
                        "phone_number, location, delivery_time, delivered, invoice_number " +
                        "FROM orders ORDER BY order_date DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                orders.add(new Order(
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
                        rs.getBoolean("delivered"),
                        rs.getString("invoice_number")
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

    public static boolean updateOrderInfo(int orderId, String customerName, String phone,
                                          String location, String deliveryTime,
                                          String notes, String status) {
        String sql =
                "UPDATE orders SET customer_name=?, phone_number=?, location=?, " +
                        "delivery_time=?, notes=?, status=? WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            stmt.setString(2, phone.isEmpty() ? null : phone);
            stmt.setString(3, location.isEmpty() ? null : location);
            stmt.setString(4, deliveryTime.isEmpty() ? null : deliveryTime);
            stmt.setString(5, notes.isEmpty() ? null : notes);
            stmt.setString(6, status);
            stmt.setInt(7, orderId);
            stmt.executeUpdate();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // ── DEDUCT INVENTORY (INGREDIENTS) BY ORDER ID ───────────────────────────
    public static void deductInventoryByOrderId(int orderId) {
        String selectSql =
                "SELECT od.quantity AS order_qty, mi.inventory_id, mi.quantity_required " +
                        "FROM order_details od " +
                        "JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
                        "WHERE od.order_id = ?";

        String deductSql =
                "UPDATE inventory SET quantity = GREATEST(0, quantity - ?) WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement selectStmt = conn.prepareStatement(selectSql);
             PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {

            selectStmt.setInt(1, orderId);
            ResultSet rs = selectStmt.executeQuery();
            int rowCount = 0;

            while (rs.next()) {
                rowCount++;
                int    orderQty         = rs.getInt("order_qty");
                int    inventoryId      = rs.getInt("inventory_id");
                double quantityRequired = rs.getDouble("quantity_required");
                double totalDeduct      = quantityRequired * orderQty;

                deductStmt.setDouble(1, totalDeduct);
                deductStmt.setInt(2, inventoryId);
                deductStmt.addBatch();
            }

            if (rowCount > 0) deductStmt.executeBatch();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── DEDUCT PACKAGING BY ORDER ID ─────────────────────────────────────────
    public static void deductPackagingByOrderId(int orderId) {
        String selectSql =
                "SELECT packaging_id, quantity FROM order_packaging WHERE order_id = ?";
        String deductSql =
                "UPDATE packaging SET quantity = GREATEST(0, quantity - ?) WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement selectStmt = conn.prepareStatement(selectSql);
             PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {

            selectStmt.setInt(1, orderId);
            ResultSet rs = selectStmt.executeQuery();
            int rowCount = 0;

            while (rs.next()) {
                rowCount++;
                deductStmt.setDouble(1, rs.getDouble("quantity"));
                deductStmt.setInt(2, rs.getInt("packaging_id"));
                deductStmt.addBatch();
            }

            if (rowCount > 0) deductStmt.executeBatch();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── LOW STOCK WARNINGS BY ORDER ID ───────────────────────────────────────
    public static List<String> getLowStockWarningsByOrderId(int orderId) {
        List<String> warnings = new ArrayList<>();
        String sql =
                "SELECT DISTINCT i.ingredient_name FROM inventory i " +
                        "JOIN menu_ingredients mi ON mi.inventory_id = i.id " +
                        "JOIN order_details od    ON od.food_id = mi.food_id " +
                        "WHERE od.order_id = ? AND i.quantity <= i.low_stock_threshold";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, orderId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) warnings.add(rs.getString("ingredient_name"));
        } catch (Exception e) {
            e.printStackTrace();
        }

        return warnings;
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