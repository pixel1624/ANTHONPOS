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

        // 1A. Sales Today
        String salesTodaySql =
                "SELECT " +
                        "  COALESCE(SUM(o.total_amount), 0) AS orders_today, " +
                        "  COALESCE((" +
                        "    SELECT SUM(r.price) FROM reservation r " +
                        "    WHERE UPPER(r.type_of_reservation) = 'FOOD' " +
                        "    AND r.status_of_order = 'Completed' " +
                        "    AND CAST(SUBSTRING(r.date, 1, 10) AS DATE) = CURRENT_DATE" +
                        "  ), 0) + COALESCE((" +
                        "    SELECT SUM(h.price) FROM history_of_reservation h " +
                        "    WHERE UPPER(h.type_of_reservation) = 'FOOD' " +
                        "    AND h.status_of_order = 'Completed' " +
                        "    AND CAST(SUBSTRING(h.date, 1, 10) AS DATE) = CURRENT_DATE" +
                        "  ), 0) AS food_res_today " +
                        "FROM orders o " +
                        "WHERE o.status = 'Completed' AND DATE(o.order_date) = CURRENT_DATE";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(salesTodaySql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                s.setTotalSalesToday(rs.getDouble("orders_today") + rs.getDouble("food_res_today"));
            }
        }

        // 1B. Sales This Week
        String salesWeekSql =
                "SELECT " +
                        "  COALESCE(SUM(o.total_amount), 0) AS orders_week, " +
                        "  COALESCE((" +
                        "    SELECT SUM(r.price) FROM reservation r " +
                        "    WHERE UPPER(r.type_of_reservation) = 'FOOD' " +
                        "    AND r.status_of_order = 'Completed' " +
                        "    AND CAST(SUBSTRING(r.date, 1, 10) AS DATE) " +
                        "        >= DATE_TRUNC('week', CURRENT_DATE) " +
                        "    AND CAST(SUBSTRING(r.date, 1, 10) AS DATE) " +
                        "        < DATE_TRUNC('week', CURRENT_DATE) + INTERVAL '7 days'" +
                        "  ), 0) + COALESCE((" +
                        "    SELECT SUM(h.price) FROM history_of_reservation h " +
                        "    WHERE UPPER(h.type_of_reservation) = 'FOOD' " +
                        "    AND h.status_of_order = 'Completed' " +
                        "    AND CAST(SUBSTRING(h.date, 1, 10) AS DATE) " +
                        "        >= DATE_TRUNC('week', CURRENT_DATE) " +
                        "    AND CAST(SUBSTRING(h.date, 1, 10) AS DATE) " +
                        "        < DATE_TRUNC('week', CURRENT_DATE) + INTERVAL '7 days'" +
                        "  ), 0) AS food_res_week " +
                        "FROM orders o " +
                        "WHERE o.status = 'Completed' " +
                        "AND o.order_date >= DATE_TRUNC('week', CURRENT_DATE) " +
                        "AND o.order_date < DATE_TRUNC('week', CURRENT_DATE) + INTERVAL '7 days'";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(salesWeekSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                s.setTotalSalesWeek(rs.getDouble("orders_week") + rs.getDouble("food_res_week"));
            }
        }

        // 1C. Sales This Month
        String salesMonthSql =
                "SELECT " +
                        "  COALESCE(SUM(o.total_amount), 0) AS orders_month, " +
                        "  COALESCE((" +
                        "    SELECT SUM(r.price) FROM reservation r " +
                        "    WHERE UPPER(r.type_of_reservation) = 'FOOD' " +
                        "    AND r.status_of_order = 'Completed' " +
                        "    AND DATE_TRUNC('month', CAST(SUBSTRING(r.date, 1, 10) AS DATE)) " +
                        "        = DATE_TRUNC('month', CURRENT_DATE)" +
                        "  ), 0) + COALESCE((" +
                        "    SELECT SUM(h.price) FROM history_of_reservation h " +
                        "    WHERE UPPER(h.type_of_reservation) = 'FOOD' " +
                        "    AND h.status_of_order = 'Completed' " +
                        "    AND DATE_TRUNC('month', CAST(SUBSTRING(h.date, 1, 10) AS DATE)) " +
                        "        = DATE_TRUNC('month', CURRENT_DATE)" +
                        "  ), 0) AS food_res_month " +
                        "FROM orders o " +
                        "WHERE o.status = 'Completed' " +
                        "AND DATE_TRUNC('month', o.order_date) = DATE_TRUNC('month', CURRENT_DATE)";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(salesMonthSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                s.setTotalSalesMonth(rs.getDouble("orders_month") + rs.getDouble("food_res_month"));
            }
        }

        // 1D. Order stats in period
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

        // 1E. Food Reservation stats — both reservation and history_of_reservation
        String foodResStatsSql =
                "SELECT " +
                        "  COALESCE(SUM(CASE WHEN COALESCE(status_of_order,'Pending') = 'Pending'   THEN 1 ELSE 0 END), 0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order = 'Completed' THEN 1 ELSE 0 END), 0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order = 'Cancelled' THEN 1 ELSE 0 END), 0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order = 'Completed' THEN price ELSE 0 END), 0) AS food_res_rev " +
                        "FROM (" +
                        "  SELECT status_of_order, price FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT status_of_order, price FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        ") combined_food";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                int frPending   = rs.getInt("pending");
                int frCompleted = rs.getInt("completed");
                int frCancelled = rs.getInt("cancelled");
                double frRev    = rs.getDouble("food_res_rev");

                s.setPendingFoodReservations(frPending);
                s.setCompletedFoodReservations(frCompleted);
                s.setCancelledFoodReservations(frCancelled);
                s.setFoodReservationRevenue(frRev);

                s.setPendingOrders(s.getPendingOrders() + frPending);
                s.setCompletedOrders(s.getCompletedOrders() + frCompleted);
                s.setCancelledOrders(s.getCancelledOrders() + frCancelled);
                s.setTotalOrders(s.getCompletedOrders());
            }
        }

        // 1F. Event Reservation stats — both reservation and history_of_reservation
        String eventResStatsSql =
                "SELECT " +
                        "  COUNT(*) AS total_res, " +
                        "  COALESCE(SUM(CASE WHEN COALESCE(status_of_order,'Pending') = 'Pending'   THEN 1 ELSE 0 END), 0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order = 'Completed' THEN 1 ELSE 0 END), 0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order = 'Cancelled' THEN 1 ELSE 0 END), 0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order = 'Completed' THEN price ELSE 0 END), 0) AS event_res_rev " +
                        "FROM (" +
                        "  SELECT status_of_order, price FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT status_of_order, price FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        ") combined_event";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setTotalReservations(rs.getInt("total_res"));
                s.setPendingReservations(rs.getInt("pending"));
                s.setCompletedReservations(rs.getInt("completed"));
                s.setCancelledReservations(rs.getInt("cancelled"));
                s.setReservationRevenue(rs.getDouble("event_res_rev"));
            }
        }

        // 1G. Compute combined revenue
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
                        "    DATE(order_date)                  AS sale_date, " +
                        "    COUNT(*)                          AS order_count, " +
                        "    COALESCE(SUM(total_amount), 0)    AS revenue, " +
                        "    COUNT(*)                          AS regular_orders, " +
                        "    0                                 AS food_res " +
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
                        "  UNION ALL " +
                        "  SELECT " +
                        "    CAST(SUBSTRING(date, 1, 10) AS DATE) AS sale_date, " +
                        "    COUNT(*)                              AS order_count, " +
                        "    COALESCE(SUM(price), 0)               AS revenue, " +
                        "    0                                     AS regular_orders, " +
                        "    COUNT(*)                              AS food_res " +
                        "  FROM history_of_reservation " +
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
            ps.setDate(5, Date.valueOf(startDate));
            ps.setDate(6, Date.valueOf(endDate));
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
    // SECTION 3 — Reservation Sales Report (Event reservations only)
    // Now includes both reservation and history_of_reservation
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationSalesRow> getReservationSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(pkg_name), ''), 'Unknown Package') AS pkg_name, " +
                        "  SUM(bookings) AS bookings, " +
                        "  SUM(revenue)  AS revenue " +
                        "FROM (" +
                        "  SELECT " +
                        "    COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') AS pkg_name, " +
                        "    COUNT(*) AS bookings, " +
                        "    COALESCE(SUM(price), 0) AS revenue " +
                        "  FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') " +
                        "  UNION ALL " +
                        "  SELECT " +
                        "    COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') AS pkg_name, " +
                        "    COUNT(*) AS bookings, " +
                        "    COALESCE(SUM(price), 0) AS revenue " +
                        "  FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY COALESCE(NULLIF(TRIM(package_name), ''), 'Unknown Package') " +
                        ") combined " +
                        "GROUP BY COALESCE(NULLIF(TRIM(pkg_name), ''), 'Unknown Package') " +
                        "ORDER BY revenue DESC";

        List<SalesReportModel.ReservationSalesRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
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
        String foodResRevSql =
                "SELECT COALESCE(SUM(price), 0) FROM (" +
                        "  SELECT price FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT price FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        ") combined_food";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResRevSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResRev = rs.getDouble(1);
        }

        double eventResRev = 0;
        String eventResRevSql =
                "SELECT COALESCE(SUM(price), 0) FROM (" +
                        "  SELECT price FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT price FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        ") combined_event";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResRevSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResRev = rs.getDouble(1);
        }

        list.add(new SalesReportModel.CombinedRevenueRow("🛒  Regular Orders",     orderRev));
        list.add(new SalesReportModel.CombinedRevenueRow("🍽  Food Reservations",   foodResRev));
        list.add(new SalesReportModel.CombinedRevenueRow("📅  Event Reservations",  eventResRev));
        list.add(new SalesReportModel.CombinedRevenueRow("─── Food Revenue Total",  orderRev + foodResRev));
        list.add(new SalesReportModel.CombinedRevenueRow("═══ GRAND TOTAL REVENUE", orderRev + foodResRev + eventResRev));
        return list;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 5 — Product Performance (best sellers)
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
                        "  COALESCE(SUM(mi.quantity_required * od.quantity * i.price), 0) AS total_cost " +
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

        String revSql =
                "SELECT " +
                        "  COALESCE(SUM(o.total_amount), 0) + COALESCE((" +
                        "    SELECT SUM(price) FROM (" +
                        "      SELECT price FROM reservation " +
                        "      WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "      AND status_of_order = 'Completed' " +
                        "      AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "      UNION ALL " +
                        "      SELECT price FROM history_of_reservation " +
                        "      WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "      AND status_of_order = 'Completed' " +
                        "      AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "    ) food_combined" +
                        "  ), 0) AS total_rev " +
                        "FROM orders o " +
                        "WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ?";

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(revSql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ps.setDate(5, Date.valueOf(startDate));
            ps.setDate(6, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) gp.setRevenue(rs.getDouble("total_rev"));
        }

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
    // Now includes both reservation and history_of_reservation
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationStatusRow> getReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') AS status, " +
                        "  COUNT(*) AS cnt " +
                        "FROM (" +
                        "  SELECT status_of_order FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT status_of_order FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        ") combined_event " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') " +
                        "ORDER BY cnt DESC";

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 11 — Food Reservation Status Report
    // Now includes both reservation and history_of_reservation
    // ═══════════════════════════════════════════════════════════════════════

    public List<SalesReportModel.ReservationStatusRow> getFoodReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT " +
                        "  COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') AS status, " +
                        "  COUNT(*) AS cnt " +
                        "FROM (" +
                        "  SELECT status_of_order FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT status_of_order FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) BETWEEN ? AND ? " +
                        ") combined_food " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order), ''), 'Pending') " +
                        "ORDER BY cnt DESC";

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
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

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 12 — Monthly Trend (last 12 months)
    // Now includes history_of_reservation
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
                "SELECT mo, SUM(revenue) AS revenue FROM (" +
                        "  SELECT " +
                        "    TO_CHAR(DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)), 'YYYY-MM') AS mo, " +
                        "    COALESCE(SUM(price), 0) AS revenue " +
                        "  FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) " +
                        "      >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "  GROUP BY DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)) " +
                        "  UNION ALL " +
                        "  SELECT " +
                        "    TO_CHAR(DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)), 'YYYY-MM') AS mo, " +
                        "    COALESCE(SUM(price), 0) AS revenue " +
                        "  FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) = 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) " +
                        "      >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "  GROUP BY DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)) " +
                        ") all_food GROUP BY mo ORDER BY mo";

        String eventResSql =
                "SELECT mo, SUM(revenue) AS revenue FROM (" +
                        "  SELECT " +
                        "    TO_CHAR(DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)), 'YYYY-MM') AS mo, " +
                        "    COALESCE(SUM(price), 0) AS revenue " +
                        "  FROM reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) " +
                        "      >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "  GROUP BY DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)) " +
                        "  UNION ALL " +
                        "  SELECT " +
                        "    TO_CHAR(DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)), 'YYYY-MM') AS mo, " +
                        "    COALESCE(SUM(price), 0) AS revenue " +
                        "  FROM history_of_reservation " +
                        "  WHERE UPPER(type_of_reservation) != 'FOOD' " +
                        "  AND status_of_order = 'Completed' " +
                        "  AND CAST(SUBSTRING(date, 1, 10) AS DATE) " +
                        "      >= DATE_TRUNC('month', CURRENT_DATE) - INTERVAL '11 months' " +
                        "  GROUP BY DATE_TRUNC('month', CAST(SUBSTRING(date, 1, 10) AS DATE)) " +
                        ") all_event GROUP BY mo ORDER BY mo";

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