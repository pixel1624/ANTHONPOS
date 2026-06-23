package com.example.orderingsystem.SalesReport;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * SalesReportDAO — All optimized SQL queries for the Sales Report module.
 * Uses PreparedStatements, COALESCE for null safety, and efficient GROUP BY queries.
 * All methods throw checked exceptions to allow callers to handle DB errors properly.
 */
public class SalesReportDAO {

    // ═══════════════════════════════════════════════════════════
    // SECTION 1 — Dashboard Summary
    // ═══════════════════════════════════════════════════════════

    /**
     * Loads all dashboard KPI metrics in a single efficient query call.
     * Returns a fully populated DashboardSummary object.
     */
    public SalesReportModel.DashboardSummary getDashboardSummary(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        SalesReportModel.DashboardSummary summary = new SalesReportModel.DashboardSummary();

        // ── Total Sales Today ──
        String todaySql =
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                        "WHERE status = 'Completed' AND DATE(order_date) = CURRENT_DATE";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(todaySql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) summary.setTotalSalesToday(rs.getDouble(1));
        }

        // ── Total Sales This Week ──
        String weekSql =
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND order_date >= DATE_TRUNC('week', CURRENT_DATE) " +
                        "AND order_date < DATE_TRUNC('week', CURRENT_DATE) + INTERVAL '7 days'";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(weekSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) summary.setTotalSalesWeek(rs.getDouble(1));
        }

        // ── Total Sales This Month ──
        String monthSql =
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND DATE_TRUNC('month', order_date) = DATE_TRUNC('month', CURRENT_DATE)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(monthSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) summary.setTotalSalesMonth(rs.getDouble(1));
        }

        // ── Order counts + average by date range ──
        String orderStatsSql =
                "SELECT " +
                        "  COUNT(*) AS total_orders, " +
                        "  COALESCE(SUM(CASE WHEN status = 'Pending'   THEN 1 ELSE 0 END), 0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN status = 'Completed' THEN 1 ELSE 0 END), 0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN status = 'Cancelled' THEN 1 ELSE 0 END), 0) AS cancelled, " +
                        "  COALESCE(AVG(CASE WHEN status = 'Completed' THEN total_amount END), 0) AS avg_order " +
                        "FROM orders " +
                        "WHERE DATE(order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(orderStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                summary.setTotalOrders(rs.getInt("total_orders"));
                summary.setPendingOrders(rs.getInt("pending"));
                summary.setCompletedOrders(rs.getInt("completed"));
                summary.setCancelledOrders(rs.getInt("cancelled"));
                summary.setAverageOrderValue(rs.getDouble("avg_order"));
            }
        }

        // ── Reservation count ──
        String resSql =
                "SELECT COUNT(*) FROM reservation " +
                        "WHERE SUBSTRING(date, 1, 10)::DATE BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(resSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) summary.setTotalReservations(rs.getInt(1));
        }

        // ── Revenue breakdown ──
        String foodRevSql =
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                        "WHERE status = 'Completed' AND DATE(order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodRevSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) summary.setFoodRevenue(rs.getDouble(1));
        }

        String resRevSql =
                "SELECT COALESCE(SUM(price), 0) FROM reservation " +
                        "WHERE status_of_order = 'Completed' " +
                        "AND SUBSTRING(date, 1, 10)::DATE BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(resRevSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) summary.setReservationRevenue(rs.getDouble(1));
        }

        summary.setTotalRevenue(summary.getFoodRevenue() + summary.getReservationRevenue());
        return summary;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 3 — Order Sales Report (grouped by date)
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.OrderSalesRow> getOrderSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.OrderSalesRow> list = new ArrayList<>();
        String sql =
                "SELECT " +
                        "  DATE(order_date) AS sale_date, " +
                        "  COUNT(*) AS order_count, " +
                        "  COALESCE(SUM(total_amount), 0) AS revenue " +
                        "FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND DATE(order_date) BETWEEN ? AND ? " +
                        "GROUP BY DATE(order_date) " +
                        "ORDER BY DATE(order_date) DESC";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.OrderSalesRow(
                        rs.getString("sale_date"),
                        rs.getInt("order_count"),
                        rs.getDouble("revenue")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 4 — Reservation Sales Report
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationSalesRow> getReservationSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.ReservationSalesRow> list = new ArrayList<>();
        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') AS pkg_name, " +
                        "  COUNT(*) AS bookings, " +
                        "  COALESCE(SUM(price), 0) AS revenue " +
                        "FROM reservation " +
                        "WHERE status_of_order = 'Completed' " +
                        "AND SUBSTRING(date, 1, 10)::DATE BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') " +
                        "ORDER BY revenue DESC";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ReservationSalesRow(
                        rs.getString("pkg_name"),
                        rs.getInt("bookings"),
                        rs.getDouble("revenue")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 5 — Combined Revenue
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.CombinedRevenueRow> getCombinedRevenue(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.CombinedRevenueRow> list = new ArrayList<>();

        // Food Orders Revenue
        String foodSql =
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                        "WHERE status = 'Completed' AND DATE(order_date) BETWEEN ? AND ?";
        double foodRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodRev = rs.getDouble(1);
        }

        // Reservation Revenue
        String resSql =
                "SELECT COALESCE(SUM(price), 0) FROM reservation " +
                        "WHERE status_of_order = 'Completed' " +
                        "AND SUBSTRING(date, 1, 10)::DATE BETWEEN ? AND ?";
        double resRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(resSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) resRev = rs.getDouble(1);
        }

        list.add(new SalesReportModel.CombinedRevenueRow("Food Orders", foodRev));
        list.add(new SalesReportModel.CombinedRevenueRow("Reservations", resRev));
        list.add(new SalesReportModel.CombinedRevenueRow("TOTAL", foodRev + resRev));
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 6 & 7 — Product Performance + Revenue per Food Item
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.ProductPerformanceRow> getProductPerformance(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.ProductPerformanceRow> list = new ArrayList<>();
        // Join order_details with orders to filter by date range and status
        String sql =
                "SELECT " +
                        "  od.food_name, " +
                        "  SUM(od.quantity) AS qty_sold, " +
                        "  COALESCE(SUM(od.subtotal), 0) AS revenue " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "WHERE o.status = 'Completed' " +
                        "AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "GROUP BY od.food_name " +
                        "ORDER BY qty_sold DESC " +
                        "LIMIT 20";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ProductPerformanceRow(
                        rs.getString("food_name"),
                        rs.getInt("qty_sold"),
                        rs.getDouble("revenue")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 8 — Payment Method Report
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.PaymentMethodRow> getPaymentMethodReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.PaymentMethodRow> list = new ArrayList<>();
        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(payment_method), ''), 'Cash') AS payment_method, " +
                        "  COALESCE(SUM(total_amount), 0) AS revenue, " +
                        "  COUNT(*) AS txn_count " +
                        "FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND DATE(order_date) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(payment_method), ''), 'Cash') " +
                        "ORDER BY revenue DESC";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.PaymentMethodRow(
                        rs.getString("payment_method"),
                        rs.getDouble("revenue"),
                        rs.getInt("txn_count")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 9 — Ingredient Cost Report
    // Calculates actual ingredient consumption from sold menu items.
    // Formula: menu_ingredients.quantity_required × order_details.quantity × inventory.price
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.IngredientCostRow> getIngredientCostReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.IngredientCostRow> list = new ArrayList<>();
        String sql =
                "SELECT " +
                        "  i.ingredient_name, " +
                        "  COALESCE(SUM(mi.quantity_required * od.quantity), 0) AS used_qty, " +
                        "  i.unit, " +
                        "  COALESCE(SUM(mi.quantity_required * od.quantity * i.price), 0) AS total_cost " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
                        "INNER JOIN inventory i ON i.id = mi.inventory_id " +
                        "WHERE o.status = 'Completed' " +
                        "AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "GROUP BY i.ingredient_name, i.unit " +
                        "ORDER BY total_cost DESC";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.IngredientCostRow(
                        rs.getString("ingredient_name"),
                        rs.getDouble("used_qty"),
                        rs.getString("unit"),
                        rs.getDouble("total_cost")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 10 — Packaging Cost Report
    // Formula: menu_packaging.quantity_required × sold quantity × packaging.price
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.PackagingCostRow> getPackagingCostReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.PackagingCostRow> list = new ArrayList<>();
        String sql =
                "SELECT " +
                        "  p.packaging_name, " +
                        "  COALESCE(SUM(mp.quantity_required * od.quantity), 0) AS used_qty, " +
                        "  p.unit, " +
                        "  COALESCE(SUM(mp.quantity_required * od.quantity * p.price), 0) AS total_cost " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_packaging mp ON od.food_id = od.food_id " +
                        "INNER JOIN packaging p ON p.id = mp.packaging_id " +
                        "WHERE o.status = 'Completed' " +
                        "AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "GROUP BY p.packaging_name, p.unit " +
                        "ORDER BY total_cost DESC";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.PackagingCostRow(
                        rs.getString("packaging_name"),
                        rs.getDouble("used_qty"),
                        rs.getString("unit"),
                        rs.getDouble("total_cost")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 11 — Gross Profit
    // Revenue - Ingredient Cost - Packaging Cost = Gross Profit
    // ═══════════════════════════════════════════════════════════

    public SalesReportModel.GrossProfit getGrossProfit(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        SalesReportModel.GrossProfit gp = new SalesReportModel.GrossProfit();

        // Revenue from completed food orders
        String revSql =
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                        "WHERE status = 'Completed' AND DATE(order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(revSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) gp.setRevenue(rs.getDouble(1));
        }

        // Ingredient cost
        String ingCostSql =
                "SELECT COALESCE(SUM(mi.quantity_required * od.quantity * i.price), 0) " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
                        "INNER JOIN inventory i ON i.id = mi.inventory_id " +
                        "WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(ingCostSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) gp.setIngredientCost(rs.getDouble(1));
        }

        // Packaging cost
        String pkgCostSql =
                "SELECT COALESCE(SUM(mp.quantity_required * od.quantity * p.price), 0) " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_packaging mp ON od.food_id = od.food_id " +
                        "INNER JOIN packaging p ON p.id = mp.packaging_id " +
                        "WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(pkgCostSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) gp.setPackagingCost(rs.getDouble(1));
        }

        double profit = gp.getRevenue() - gp.getIngredientCost() - gp.getPackagingCost();
        gp.setGrossProfit(profit);
        double margin = gp.getRevenue() > 0 ? (profit / gp.getRevenue()) * 100.0 : 0.0;
        gp.setGrossMarginPercent(margin);
        return gp;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 12 — Reservation Status Report
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationStatusRow> getReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') AS status, " +
                        "  COUNT(*) AS cnt " +
                        "FROM reservation " +
                        "WHERE SUBSTRING(date, 1, 10)::DATE BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') " +
                        "ORDER BY cnt DESC";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ReservationStatusRow(
                        rs.getString("status"),
                        rs.getInt("cnt")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // SECTION 13 — Monthly Trend Report (last 12 months)
    // ═══════════════════════════════════════════════════════════

    public List<SalesReportModel.MonthlyTrendRow> getMonthlyTrendReport() throws SQLException {

        List<SalesReportModel.MonthlyTrendRow> list = new ArrayList<>();

        // Food revenue by month
        String foodSql =
                "SELECT " +
                        "  TO_CHAR(DATE_TRUNC('month', order_date), 'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(total_amount), 0) AS revenue " +
                        "FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND order_date >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month', order_date) " +
                        "ORDER BY DATE_TRUNC('month', order_date)";

        // Reservation revenue by month
        String resSql =
                "SELECT " +
                        "  TO_CHAR(DATE_TRUNC('month', SUBSTRING(date, 1, 10)::DATE), 'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(price), 0) AS revenue " +
                        "FROM reservation " +
                        "WHERE status_of_order = 'Completed' " +
                        "AND SUBSTRING(date, 1, 10)::DATE >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month', SUBSTRING(date, 1, 10)::DATE) " +
                        "ORDER BY DATE_TRUNC('month', SUBSTRING(date, 1, 10)::DATE)";

        java.util.Map<String, Double> foodMap = new java.util.LinkedHashMap<>();
        java.util.Map<String, Double> resMap  = new java.util.LinkedHashMap<>();

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) foodMap.put(rs.getString("mo"), rs.getDouble("revenue"));
        }

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(resSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) resMap.put(rs.getString("mo"), rs.getDouble("revenue"));
        }

        // Merge: generate the last 12 months in order
        java.time.LocalDate now = java.time.LocalDate.now();
        for (int i = 11; i >= 0; i--) {
            java.time.LocalDate mo = now.minusMonths(i).withDayOfMonth(1);
            String key = String.format("%04d-%02d", mo.getYear(), mo.getMonthValue());
            String label = mo.getMonth().getDisplayName(
                    java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH
            ) + " " + mo.getYear();
            double food = foodMap.getOrDefault(key, 0.0);
            double res  = resMap.getOrDefault(key, 0.0);
            list.add(new SalesReportModel.MonthlyTrendRow(label, food, res));
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════
    // Helper: Total ingredient cost (for export / profit sheet)
    // ═══════════════════════════════════════════════════════════

    public double getTotalIngredientCost(LocalDate startDate, LocalDate endDate) throws SQLException {
        String sql =
                "SELECT COALESCE(SUM(mi.quantity_required * od.quantity * i.price), 0) " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
                        "INNER JOIN inventory i ON i.id = mi.inventory_id " +
                        "WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }

    public double getTotalPackagingCost(LocalDate startDate, LocalDate endDate) throws SQLException {
        String sql =
                "SELECT COALESCE(SUM(mp.quantity_required * od.quantity * p.price), 0) " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_packaging mp ON od.food_id = od.food_id " +
                        "INNER JOIN packaging p ON p.id = mp.packaging_id " +
                        "WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }
}