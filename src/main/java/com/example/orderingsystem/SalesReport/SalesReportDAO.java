package com.example.orderingsystem.SalesReport;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SalesReportDAO {

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 1 — Dashboard Summary
    // ═══════════════════════════════════════════════════════════════════════

    public SalesReportModel.DashboardSummary getDashboardSummary(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        SalesReportModel.DashboardSummary s = new SalesReportModel.DashboardSummary();

        LocalDate today = LocalDate.now();

        // ── 1A. Sales Today ──
        // Orders today
        double ordersSalesToday = 0;
        String ordersTodaySql =
                "SELECT COALESCE(SUM(total_amount), 0) AS rev " +
                        "FROM orders " +
                        "WHERE status = 'Completed' AND DATE(order_date) = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(ordersTodaySql)) {
            ps.setDate(1, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) ordersSalesToday = rs.getDouble("rev");
        }

        // Food reservations today
        double foodResToday = 0;
        String foodResTodaySql =
                "SELECT COALESCE(SUM(price), 0) AS rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResTodaySql)) {
            ps.setDate(1, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResToday = rs.getDouble("rev");
        }

        // Event reservations today
        double eventResToday = 0;
        String eventResTodaySql =
                "SELECT COALESCE(SUM(price), 0) AS rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResTodaySql)) {
            ps.setDate(1, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResToday = rs.getDouble("rev");
        }

        s.setTotalSalesToday(ordersSalesToday + foodResToday + eventResToday);

        // ── 1B. Sales This Week ──
        LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);

        double ordersWeek = 0;
        String ordersWeekSql =
                "SELECT COALESCE(SUM(total_amount), 0) AS rev " +
                        "FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND DATE(order_date) >= ? AND DATE(order_date) <= ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(ordersWeekSql)) {
            ps.setDate(1, Date.valueOf(weekStart));
            ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) ordersWeek = rs.getDouble("rev");
        }

        double foodResWeek = 0;
        String foodResWeekSql =
                "SELECT COALESCE(SUM(price), 0) AS rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) >= ? " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) <= ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResWeekSql)) {
            ps.setDate(1, Date.valueOf(weekStart));
            ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResWeek = rs.getDouble("rev");
        }

        double eventResWeek = 0;
        String eventResWeekSql =
                "SELECT COALESCE(SUM(price), 0) AS rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) >= ? " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) <= ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResWeekSql)) {
            ps.setDate(1, Date.valueOf(weekStart));
            ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResWeek = rs.getDouble("rev");
        }

        s.setTotalSalesWeek(ordersWeek + foodResWeek + eventResWeek);

        // ── 1C. Sales This Month ──
        LocalDate monthStart = today.withDayOfMonth(1);

        double ordersMonth = 0;
        String ordersMonthSql =
                "SELECT COALESCE(SUM(total_amount), 0) AS rev " +
                        "FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND DATE(order_date) >= ? AND DATE(order_date) <= ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(ordersMonthSql)) {
            ps.setDate(1, Date.valueOf(monthStart));
            ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) ordersMonth = rs.getDouble("rev");
        }

        double foodResMonth = 0;
        String foodResMonthSql =
                "SELECT COALESCE(SUM(price), 0) AS rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) >= ? " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) <= ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResMonthSql)) {
            ps.setDate(1, Date.valueOf(monthStart));
            ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResMonth = rs.getDouble("rev");
        }

        double eventResMonth = 0;
        String eventResMonthSql =
                "SELECT COALESCE(SUM(price), 0) AS rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) >= ? " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) <= ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResMonthSql)) {
            ps.setDate(1, Date.valueOf(monthStart));
            ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResMonth = rs.getDouble("rev");
        }

        s.setTotalSalesMonth(ordersMonth + foodResMonth + eventResMonth);

        // ── 1D. Order stats in selected date range ──
        String orderStatsSql =
                "SELECT " +
                        "  COALESCE(SUM(CASE WHEN status = 'Pending'   THEN 1 ELSE 0 END), 0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN status = 'Completed' THEN 1 ELSE 0 END), 0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN status = 'Cancelled' THEN 1 ELSE 0 END), 0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN status = 'Completed' THEN total_amount ELSE 0 END), 0) AS order_rev, " +
                        "  COALESCE(AVG(CASE WHEN status = 'Completed' THEN total_amount END), 0) AS avg_order " +
                        "FROM orders " +
                        "WHERE DATE(order_date) BETWEEN ? AND ?";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(orderStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setOrderRevenue(rs.getDouble("order_rev"));
                s.setAverageOrderValue(rs.getDouble("avg_order"));
                s.setPendingOrders(rs.getInt("pending"));
                s.setCompletedOrders(rs.getInt("completed"));
                s.setCancelledOrders(rs.getInt("cancelled"));
            }
        }

        // ── 1E. Food Reservation stats in selected date range ──
        // KEY FIX: uses BETWEEN startDate and endDate, not just today
        String foodResStatsSql =
                "SELECT " +
                        "  COALESCE(SUM(CASE WHEN status_of_order IS NULL " +
                        "     OR UPPER(TRIM(status_of_order)) = 'PENDING' " +
                        "     OR UPPER(TRIM(status_of_order)) = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order) = 'Completed' THEN 1 ELSE 0 END), 0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order) = 'Cancelled' THEN 1 ELSE 0 END), 0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order) = 'Completed' THEN price ELSE 0 END), 0) AS food_res_rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ?";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setPendingFoodReservations(rs.getInt("pending"));
                s.setCompletedFoodReservations(rs.getInt("completed"));
                s.setCancelledFoodReservations(rs.getInt("cancelled"));
                s.setFoodReservationRevenue(rs.getDouble("food_res_rev"));
            }
        }

        // ── 1F. Event Reservation stats in selected date range ──
        // KEY FIX: uses BETWEEN startDate and endDate, not just today
        String eventResStatsSql =
                "SELECT " +
                        "  COUNT(*) AS total_res, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order IS NULL " +
                        "     OR UPPER(TRIM(status_of_order)) = 'PENDING' " +
                        "     OR UPPER(TRIM(status_of_order)) = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order) = 'Completed' THEN 1 ELSE 0 END), 0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order) = 'Cancelled' THEN 1 ELSE 0 END), 0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order) = 'Completed' THEN price ELSE 0 END), 0) AS event_res_rev " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ?";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setTotalReservations(rs.getInt("total_res"));
                s.setPendingReservations(rs.getInt("pending"));
                s.setCompletedReservations(rs.getInt("completed"));
                s.setCancelledReservations(rs.getInt("cancelled"));
                s.setReservationRevenue(rs.getDouble("event_res_rev"));
            }
        }

        // ── 1G. Combine counts ──
        // Pending/Completed/Cancelled shown in dashboard = orders + food reservations + event reservations
        s.setPendingOrders(s.getPendingOrders() + s.getPendingFoodReservations() + s.getPendingReservations());
        s.setCompletedOrders(s.getCompletedOrders() + s.getCompletedFoodReservations() + s.getCompletedReservations());
        s.setCancelledOrders(s.getCancelledOrders() + s.getCancelledFoodReservations() + s.getCancelledReservations());
        s.setTotalOrders(s.getCompletedOrders());

        // ── 1H. Revenue totals ──
        s.setFoodRevenue(s.getOrderRevenue() + s.getFoodReservationRevenue());
        s.setTotalRevenue(s.getFoodRevenue() + s.getReservationRevenue());

        return s;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 2 — Order Sales Report
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.OrderSalesRow> getOrderSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  sale_date, " +
                        "  SUM(order_count)    AS order_count, " +
                        "  SUM(revenue)        AS revenue, " +
                        "  SUM(regular_orders) AS regular_orders, " +
                        "  SUM(food_res)       AS food_res " +
                        "FROM (" +
                        "  SELECT " +
                        "    DATE(order_date)               AS sale_date, " +
                        "    COUNT(*)                       AS order_count, " +
                        "    COALESCE(SUM(total_amount), 0) AS revenue, " +
                        "    COUNT(*)                       AS regular_orders, " +
                        "    0                              AS food_res " +
                        "  FROM orders " +
                        "  WHERE status = 'Completed' " +
                        "  AND DATE(order_date) BETWEEN ? AND ? " +
                        "  GROUP BY DATE(order_date) " +
                        "  UNION ALL " +
                        "  SELECT " +
                        "    CAST(SUBSTRING(date, 1, 10) AS DATE) AS sale_date, " +
                        "    COUNT(*)                              AS order_count, " +
                        "    COALESCE(SUM(price), 0)               AS revenue, " +
                        "    0                                     AS regular_orders, " +
                        "    COUNT(*)                              AS food_res " +
                        "  FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY CAST(SUBSTRING(date, 1, 10) AS DATE) " +
                        ") combined " +
                        "GROUP BY sale_date " +
                        "ORDER BY sale_date DESC";

        List<SalesReportModel.OrderSalesRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.OrderSalesRow(
                        rs.getString("sale_date"),
                        rs.getInt("order_count"),
                        rs.getDouble("revenue"),
                        rs.getInt("regular_orders"),
                        rs.getInt("food_res")
                ));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 3 — Reservation Sales Report (Event only)
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationSalesRow> getReservationSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') AS pkg_name, " +
                        "  COUNT(*) AS bookings, " +
                        "  COALESCE(SUM(price), 0) AS revenue " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') " +
                        "ORDER BY revenue DESC";

        List<SalesReportModel.ReservationSalesRow> list = new ArrayList<>();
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 4 — Combined Revenue Breakdown
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.CombinedRevenueRow> getCombinedRevenue(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.CombinedRevenueRow> list = new ArrayList<>();

        double orderRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                             "WHERE status = 'Completed' AND DATE(order_date) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) orderRev = rs.getDouble(1);
        }

        double foodResRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price), 0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                             "AND status_of_order = 'Completed' " +
                             "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResRev = rs.getDouble(1);
        }

        double eventResRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price), 0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                             "AND status_of_order = 'Completed' " +
                             "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResRev = rs.getDouble(1);
        }

        list.add(new SalesReportModel.CombinedRevenueRow("🛒  Regular Orders",      orderRev));
        list.add(new SalesReportModel.CombinedRevenueRow("🍽  Food Reservations",   foodResRev));
        list.add(new SalesReportModel.CombinedRevenueRow("📅  Event Reservations",  eventResRev));
        list.add(new SalesReportModel.CombinedRevenueRow("─── Food Revenue Total",  orderRev + foodResRev));
        list.add(new SalesReportModel.CombinedRevenueRow("═══ GRAND TOTAL REVENUE", orderRev + foodResRev + eventResRev));
        return list;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 5 — Product Performance
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ProductPerformanceRow> getProductPerformance(
            LocalDate startDate, LocalDate endDate) throws SQLException {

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

        List<SalesReportModel.ProductPerformanceRow> list = new ArrayList<>();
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 6 — Payment Method Report
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.PaymentMethodRow> getPaymentMethodReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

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

        List<SalesReportModel.PaymentMethodRow> list = new ArrayList<>();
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 7 — Ingredient Cost Report
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.IngredientCostRow> getIngredientCostReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  i.ingredient_name, " +
                        "  COALESCE(SUM(mi.quantity_required * od.quantity), 0) AS used_qty, " +
                        "  i.unit, " +
                        "  COALESCE(SUM((i.price / NULLIF(i.price_quantity, 0)) * mi.quantity_required * od.quantity), 0) AS total_cost " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
                        "INNER JOIN inventory i ON i.id = mi.inventory_id " +
                        "WHERE o.status = 'Completed' " +
                        "AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "GROUP BY i.ingredient_name, i.unit " +
                        "ORDER BY total_cost DESC";

        List<SalesReportModel.IngredientCostRow> list = new ArrayList<>();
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 8 — Packaging Cost Report
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.PackagingCostRow> getPackagingCostReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  p.packaging_name, " +
                        "  COALESCE(SUM(mp.quantity_required * od.quantity), 0) AS used_qty, " +
                        "  p.unit, " +
                        "  COALESCE(SUM(mp.quantity_required * od.quantity * p.price), 0) AS total_cost " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_packaging mp ON mp.menu_item_name = od.food_name " +
                        "INNER JOIN packaging p ON p.id = mp.packaging_id " +
                        "WHERE o.status = 'Completed' " +
                        "AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "GROUP BY p.packaging_name, p.unit " +
                        "ORDER BY total_cost DESC";

        List<SalesReportModel.PackagingCostRow> list = new ArrayList<>();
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 9 — Gross Profit
    // ═══════════════════════════════════════════════════════════════════════

    public SalesReportModel.GrossProfit getGrossProfit(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        SalesReportModel.GrossProfit gp = new SalesReportModel.GrossProfit();

        // Revenue = completed orders + completed food reservations + completed event reservations
        double orderRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
                             "WHERE status = 'Completed' AND DATE(order_date) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) orderRev = rs.getDouble(1);
        }

        double foodResRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price), 0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                             "AND status_of_order = 'Completed' " +
                             "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResRev = rs.getDouble(1);
        }

        double eventResRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price), 0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                             "AND status_of_order = 'Completed' " +
                             "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResRev = rs.getDouble(1);
        }

        gp.setRevenue(orderRev + foodResRev + eventResRev);

        String ingCostSql =
                "SELECT COALESCE(SUM((i.price / NULLIF(i.price_quantity, 0)) * mi.quantity_required * od.quantity), 0) " +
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

        String pkgCostSql =
                "SELECT COALESCE(SUM(mp.quantity_required * od.quantity * p.price), 0) " +
                        "FROM order_details od " +
                        "INNER JOIN orders o ON od.order_id = o.id " +
                        "INNER JOIN menu_packaging mp ON mp.menu_item_name = od.food_name " +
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 10 — Event Reservation Status Report
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationStatusRow> getReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') AS status, " +
                        "  COUNT(*) AS cnt " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') " +
                        "ORDER BY cnt DESC";

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ReservationStatusRow(
                        rs.getString("status"), rs.getInt("cnt")));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 11 — Food Reservation Status Report
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationStatusRow> getFoodReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') AS status, " +
                        "  COUNT(*) AS cnt " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') " +
                        "ORDER BY cnt DESC";

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ReservationStatusRow(
                        rs.getString("status"), rs.getInt("cnt")));
            }
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 12 — Monthly Trend (last 12 months)
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.MonthlyTrendRow> getMonthlyTrendReport() throws SQLException {

        String ordersSql =
                "SELECT " +
                        "  TO_CHAR(DATE_TRUNC('month', order_date), 'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(total_amount), 0) AS revenue " +
                        "FROM orders " +
                        "WHERE status = 'Completed' " +
                        "AND order_date >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month', order_date) " +
                        "ORDER BY DATE_TRUNC('month', order_date)";

        String foodResSql =
                "SELECT " +
                        "  TO_CHAR(DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)), 'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(price), 0) AS revenue " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)) " +
                        "ORDER BY mo";

        String eventResSql =
                "SELECT " +
                        "  TO_CHAR(DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)), 'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(price), 0) AS revenue " +
                        "FROM reservation " +
                        "WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "AND status_of_order = 'Completed' " +
                        "AND CAST(SUBSTRING(date, 1, 10) AS DATE) >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)) " +
                        "ORDER BY mo";

        Map<String, Double> ordersMap   = new LinkedHashMap<>();
        Map<String, Double> foodResMap  = new LinkedHashMap<>();
        Map<String, Double> eventResMap = new LinkedHashMap<>();

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(ordersSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) ordersMap.put(rs.getString("mo"), rs.getDouble("revenue"));
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) foodResMap.put(rs.getString("mo"), rs.getDouble("revenue"));
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) eventResMap.put(rs.getString("mo"), rs.getDouble("revenue"));
        }

        List<SalesReportModel.MonthlyTrendRow> list = new ArrayList<>();
        LocalDate now = LocalDate.now();
        for (int i = 11; i >= 0; i--) {
            LocalDate mo  = now.minusMonths(i).withDayOfMonth(1);
            String key    = String.format("%04d-%02d", mo.getYear(), mo.getMonthValue());
            String label  = mo.getMonth().getDisplayName(
                    java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH
            ) + " " + mo.getYear();
            list.add(new SalesReportModel.MonthlyTrendRow(
                    label,
                    ordersMap.getOrDefault(key, 0.0),
                    foodResMap.getOrDefault(key, 0.0),
                    eventResMap.getOrDefault(key, 0.0)
            ));
        }
        return list;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════════════

    public double getTotalIngredientCost(LocalDate startDate, LocalDate endDate) throws SQLException {
        String sql =
                "SELECT COALESCE(SUM((i.price / NULLIF(i.price_quantity, 0)) * mi.quantity_required * od.quantity), 0) " +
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
                        "INNER JOIN menu_packaging mp ON mp.menu_item_name = od.food_name " +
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