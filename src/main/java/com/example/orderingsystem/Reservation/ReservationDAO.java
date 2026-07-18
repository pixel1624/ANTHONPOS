package com.example.orderingsystem.Reservation;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ReservationDAO {

    private static final DateTimeFormatter INVOICE_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd");

    // ── Inner class for food item line entries ────────────────────────────
    public static class FoodItem {
        public final int    foodId;
        public final String name;
        public final double price;
        public final int    quantity;

        public FoodItem(int foodId, String name, double price, int quantity) {
            this.foodId   = foodId;
            this.name     = name;
            this.price    = price;
            this.quantity = quantity;
        }
    }

    // ── Inner class for packaging line entries ─────────────────────────────
    /**
     * Mirrors order_packaging's role for regular POS orders: persists which
     * packaging items (and how much of each) were selected for a food
     * reservation at creation time, so deduction can happen later, once the
     * reservation is marked Completed — exactly like order_packaging feeds
     * OrderDAO.deductPackagingByOrderId().
     */
    public static class PackagingItem {
        public final int    packagingId;
        public final double quantity;

        public PackagingItem(int packagingId, double quantity) {
            this.packagingId = packagingId;
            this.quantity    = quantity;
        }
    }

    // ── Create reservation_food_items table if not exists ─────────────────
    static {
        String sql = "CREATE TABLE IF NOT EXISTS reservation_food_items (" +
                "id BIGSERIAL PRIMARY KEY, " +
                "reservation_id INTEGER NOT NULL, " +
                "food_id INTEGER NOT NULL, " +
                "food_name VARCHAR(255) NOT NULL, " +
                "quantity INTEGER NOT NULL DEFAULT 1, " +
                "price DECIMAL(10,2) NOT NULL DEFAULT 0.00)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[ReservationDAO] reservation_food_items init: " + e.getMessage());
        }
    }

    // ── Create reservation_packaging table if not exists ───────────────────
    /**
     * Stores packaging selections made when a food reservation is created.
     * The `deducted` flag prevents double-deduction if a reservation's
     * completion path is somehow triggered more than once.
     */
    static {
        String sql = "CREATE TABLE IF NOT EXISTS reservation_packaging (" +
                "id BIGSERIAL PRIMARY KEY, " +
                "reservation_id INTEGER NOT NULL, " +
                "packaging_id INTEGER NOT NULL, " +
                "quantity NUMERIC NOT NULL DEFAULT 1, " +
                "deducted BOOLEAN NOT NULL DEFAULT FALSE)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[ReservationDAO] reservation_packaging init: " + e.getMessage());
        }
    }

    // ── Ensure invoice_number column exists on Reservation ──────────────────
    /**
     * The original `reservation` table (see schema) has no invoice_number
     * column. Rather than requiring a manual migration, this adds it
     * automatically on startup — mirroring how the two static blocks above
     * already create their tables defensively. Safe to run every launch:
     * "IF NOT EXISTS" makes it a no-op once the column is there.
     */
    static {
        String sql = "ALTER TABLE Reservation ADD COLUMN IF NOT EXISTS invoice_number TEXT";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[ReservationDAO] invoice_number column init: " + e.getMessage() +
                    " — if this persists, run manually: " +
                    "ALTER TABLE public.reservation ADD COLUMN IF NOT EXISTS invoice_number TEXT;");
        }
    }

    /**
     * Builds an invoice number in the format RES-YYYYMMDD-0000, where the
     * numeric part is the Reservation ID, zero-padded to 4 digits. Kept
     * distinct from OrderDAO's "INV-" prefix so receipts/invoices printed
     * from Reservations are never confused with POS order invoices, even
     * though both ultimately live in different tables with independent
     * auto-increment ids.
     */
    public static String generateInvoiceNumber(int reservationId, LocalDateTime createdAt) {
        return "RES-" + createdAt.format(INVOICE_DATE_FMT) + "-" + String.format("%04d", reservationId);
    }

    /**
     * Inserts a reservation row and returns the generated ID, or -1 on failure.
     * Also generates and stores the invoice number in the same row, exactly
     * like OrderDAO.saveOrder() does for orders (insert → get generated id →
     * update with the invoice number derived from that id).
     */
    public int addReservation(String name, String contact, String type,
                              String date, int orderPackage, int totalGuests,
                              String address, String paymentMethod, String notes,
                              String packageName, double price, String customOrder,
                              String paymentType, double amountPaid, double balance) {

        String insertSql = "INSERT INTO Reservation (NAME_OF_CLIENT, CONTACT_NUMBER, TYPE_OF_RESERVATION, " +
                "DATE, ORDER_PACKAGE, TOTAL_GUESTS, ADDRESS, PAYMENT_METHOD, NOTES, " +
                "PACKAGE_NAME, PRICE, CUSTOM_ORDER, PAYMENT_TYPE, AMOUNT_PAID, BALANCE) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        String invoiceSql = "UPDATE Reservation SET invoice_number = ? WHERE id = ?";

        LocalDateTime createdAt = LocalDateTime.now();

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            int reservationId;

            try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, name);
                stmt.setString(2, contact);
                stmt.setString(3, type);
                stmt.setString(4, date);
                stmt.setInt(5, orderPackage);
                stmt.setInt(6, totalGuests);
                stmt.setString(7, address);
                stmt.setString(8, paymentMethod);
                stmt.setString(9, notes);
                stmt.setString(10, packageName);
                stmt.setDouble(11, price);
                stmt.setString(12, customOrder);
                stmt.setString(13, paymentType);
                stmt.setDouble(14, amountPaid);
                stmt.setDouble(15, balance);

                stmt.executeUpdate();

                ResultSet keys = stmt.getGeneratedKeys();
                if (keys.next()) reservationId = keys.getInt(1);
                else { conn.rollback(); return -1; }
            }

            try (PreparedStatement stmt = conn.prepareStatement(invoiceSql)) {
                String invoiceNumber = generateInvoiceNumber(reservationId, createdAt);
                stmt.setString(1, invoiceNumber);
                stmt.setInt(2, reservationId);
                stmt.executeUpdate();
            }

            conn.commit();
            return reservationId;

        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    /** Fetches the invoice number for a reservation, e.g. RES-20260718-0007. */
    public static String getInvoiceNumber(int reservationId) {
        String sql = "SELECT invoice_number FROM Reservation WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, reservationId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getString("invoice_number");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Saves individual food items for a food reservation.
     * Call after addReservation() when type is "Food".
     * These rows are the reservation-equivalent of order_details — and are
     * what the deduction methods below read from (NOT the free-text
     * customOrder string).
     */
    public boolean saveReservationFoodItems(int reservationId, List<FoodItem> items) {
        if (items == null || items.isEmpty()) return true;

        String sql = "INSERT INTO reservation_food_items " +
                "(reservation_id, food_id, food_name, quantity, price) VALUES (?,?,?,?,?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            for (FoodItem item : items) {
                stmt.setInt(1, reservationId);
                stmt.setInt(2, item.foodId);
                stmt.setString(3, item.name);
                stmt.setInt(4, item.quantity);
                stmt.setDouble(5, item.price);
                stmt.addBatch();
            }
            stmt.executeBatch();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Returns the saved food-item lines for a reservation — used to rebuild
     * the receipt/invoice item list when reprinting a food reservation that
     * was created in a *previous* app session (i.e. the in-memory "last
     * saved" snapshot isn't available because the app was restarted).
     */
    public static List<FoodItem> getReservationFoodItems(int reservationId) {
        List<FoodItem> items = new ArrayList<>();
        String sql = "SELECT food_id, food_name, price, quantity FROM reservation_food_items WHERE reservation_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, reservationId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                items.add(new FoodItem(
                        rs.getInt("food_id"),
                        rs.getString("food_name"),
                        rs.getDouble("price"),
                        rs.getInt("quantity")));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return items;
    }

    /**
     * Saves the packaging selections for a food reservation.
     * Call after addReservation() when type is "Food". Quantities passed in
     * should already be the TOTAL quantity needed for the whole reservation
     * (i.e. per-dish packaging quantity × dish quantity).
     *
     * IMPORTANT: nothing is deducted from inventory here — this only records
     * what *will* need to be deducted once the reservation is marked
     * Completed. See deductPackagingByReservationId() below, which is the
     * exact mirror of OrderDAO.deductPackagingByOrderId().
     */
    public boolean saveReservationPackaging(int reservationId, List<PackagingItem> items) {
        if (items == null || items.isEmpty()) return true;

        String sql = "INSERT INTO reservation_packaging " +
                "(reservation_id, packaging_id, quantity) VALUES (?,?,?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            for (PackagingItem item : items) {
                stmt.setInt(1, reservationId);
                stmt.setInt(2, item.packagingId);
                stmt.setDouble(3, item.quantity);
                stmt.addBatch();
            }
            stmt.executeBatch();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // DEDUCTION METHODS — mirror OrderDAO.deductInventoryByOrderId() and
    // OrderDAO.deductPackagingByOrderId() exactly, but read from
    // reservation_food_items / reservation_packaging instead of
    // order_details / order_packaging. Called ONLY from HomeController when
    // a food reservation is marked Completed — identical timing to when
    // regular orders get deducted.
    // ════════════════════════════════════════════════════════════════════

    public static void deductInventoryByReservationId(int reservationId) {
        String selectSql =
                "SELECT rfi.quantity AS res_qty, mi.inventory_id, mi.quantity_required " +
                        "FROM reservation_food_items rfi " +
                        "JOIN menu_ingredients mi ON mi.food_id = rfi.food_id " +
                        "WHERE rfi.reservation_id = ?";

        String deductSql =
                "UPDATE inventory SET quantity = GREATEST(0, quantity - ?) WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement selectStmt = conn.prepareStatement(selectSql);
             PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {

            selectStmt.setInt(1, reservationId);
            ResultSet rs = selectStmt.executeQuery();
            int rowCount = 0;

            while (rs.next()) {
                rowCount++;
                int    resQty           = rs.getInt("res_qty");
                int    inventoryId      = rs.getInt("inventory_id");
                double quantityRequired = rs.getDouble("quantity_required");
                double totalDeduct      = quantityRequired * resQty;

                deductStmt.setDouble(1, totalDeduct);
                deductStmt.setInt(2, inventoryId);
                deductStmt.addBatch();
            }

            if (rowCount > 0) deductStmt.executeBatch();
            System.out.println("[ReservationDAO] Ingredient inventory deducted for reservation #" + reservationId);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void deductPackagingByReservationId(int reservationId) {
        String lookupSql =
                "SELECT id, packaging_id, quantity FROM reservation_packaging " +
                        "WHERE reservation_id = ? AND deducted = FALSE";
        String deductSql =
                "UPDATE packaging SET quantity = GREATEST(0, quantity - ?) WHERE id = ?";
        String markDeductedSql =
                "UPDATE reservation_packaging SET deducted = TRUE WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement lookup       = conn.prepareStatement(lookupSql);
                 PreparedStatement deduct       = conn.prepareStatement(deductSql);
                 PreparedStatement markDeducted = conn.prepareStatement(markDeductedSql)) {

                lookup.setInt(1, reservationId);
                ResultSet rs = lookup.executeQuery();

                List<Integer> rowIds = new ArrayList<>();
                boolean hasBatch = false;

                while (rs.next()) {
                    int rowId       = rs.getInt("id");
                    int packagingId = rs.getInt("packaging_id");
                    double qty      = rs.getDouble("quantity");

                    deduct.setDouble(1, qty);
                    deduct.setInt(2, packagingId);
                    deduct.addBatch();
                    hasBatch = true;

                    rowIds.add(rowId);
                }
                rs.close();

                if (hasBatch) {
                    deduct.executeBatch();
                    for (int rowId : rowIds) {
                        markDeducted.setInt(1, rowId);
                        markDeducted.addBatch();
                    }
                    markDeducted.executeBatch();
                }

                conn.commit();
                System.out.println("[ReservationDAO] Packaging deducted for reservation #" + reservationId);

            } catch (SQLException e) {
                conn.rollback();
                e.printStackTrace();
                System.err.println("[ReservationDAO] Packaging deduction failed, rolled back.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static List<String> getLowStockWarningsByReservationId(int reservationId) {
        List<String> warnings = new ArrayList<>();
        String sql =
                "SELECT DISTINCT i.ingredient_name FROM inventory i " +
                        "JOIN menu_ingredients mi ON mi.inventory_id = i.id " +
                        "JOIN reservation_food_items rfi ON rfi.food_id = mi.food_id " +
                        "WHERE rfi.reservation_id = ? AND i.quantity <= i.low_stock_threshold";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, reservationId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) warnings.add(rs.getString("ingredient_name"));
        } catch (Exception e) {
            e.printStackTrace();
        }

        return warnings;
    }
}