package com.example.orderingsystem.SalesReport;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SalesReportDAO {

    private void ensureReservationFoodItemsTable() {
        String sql = "CREATE TABLE IF NOT EXISTS reservation_food_items (" +
                "id BIGSERIAL PRIMARY KEY, " +
                "reservation_id INTEGER NOT NULL, " +
                "food_id INTEGER NOT NULL, " +
                "food_name VARCHAR(255) NOT NULL, " +
                "quantity INTEGER NOT NULL DEFAULT 1, " +
                "price DECIMAL(10,2) NOT NULL DEFAULT 0.00)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[SalesReportDAO] reservation_food_items check: " + e.getMessage());
        }
    }

    /**
     * Ensures reservation_packaging exists (mirrors ReservationDAO's static init,
     * needed here too since SalesReportDAO can run before any reservation is
     * ever created in a fresh DB).
     */
    private void ensureReservationPackagingTable() {
        String sql = "CREATE TABLE IF NOT EXISTS reservation_packaging (" +
                "id BIGSERIAL PRIMARY KEY, " +
                "reservation_id INTEGER NOT NULL, " +
                "packaging_id INTEGER NOT NULL, " +
                "quantity NUMERIC NOT NULL DEFAULT 1, " +
                "deducted BOOLEAN NOT NULL DEFAULT FALSE)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[SalesReportDAO] reservation_packaging check: " + e.getMessage());
        }
    }

    public SalesReportModel.DashboardSummary getDashboardSummary(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        SalesReportModel.DashboardSummary s = new SalesReportModel.DashboardSummary();
        LocalDate today = LocalDate.now();

        // ── 1A. Sales Today ──
        double ordersSalesToday = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount),0) FROM orders " +
                             "WHERE status='Completed' AND DATE(order_date)=?")) {
            ps.setDate(1, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) ordersSalesToday = rs.getDouble(1);
        }
        double foodResToday = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE)=?")) {
            ps.setDate(1, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResToday = rs.getDouble(1);
        }
        double eventResToday = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)!='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE)=?")) {
            ps.setDate(1, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResToday = rs.getDouble(1);
        }
        s.setTotalSalesToday(ordersSalesToday + foodResToday + eventResToday);

        // ── 1B. Sales This Week ──
        LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);
        double ordersWeek = 0, foodResWeek = 0, eventResWeek = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount),0) FROM orders " +
                             "WHERE status='Completed' AND DATE(order_date) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(weekStart)); ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) ordersWeek = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(weekStart)); ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResWeek = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)!='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(weekStart)); ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResWeek = rs.getDouble(1);
        }
        s.setTotalSalesWeek(ordersWeek + foodResWeek + eventResWeek);

        // ── 1C. Sales This Month ──
        LocalDate monthStart = today.withDayOfMonth(1);
        double ordersMonth = 0, foodResMonth = 0, eventResMonth = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount),0) FROM orders " +
                             "WHERE status='Completed' AND DATE(order_date) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(monthStart)); ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) ordersMonth = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(monthStart)); ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResMonth = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)!='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(monthStart)); ps.setDate(2, Date.valueOf(today));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResMonth = rs.getDouble(1);
        }
        s.setTotalSalesMonth(ordersMonth + foodResMonth + eventResMonth);

        // ── 1D. Period regular order stats ──
        int periodOrdersCompleted = 0;
        String orderStatsSql =
                "SELECT " +
                        "  COALESCE(SUM(CASE WHEN status='Pending'   THEN 1 ELSE 0 END),0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN status='Completed' THEN 1 ELSE 0 END),0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN status='Cancelled' THEN 1 ELSE 0 END),0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN status='Completed' THEN total_amount ELSE 0 END),0) AS order_rev, " +
                        "  COALESCE(AVG(CASE WHEN status='Completed' THEN total_amount END),0) AS avg_order " +
                        "FROM orders WHERE DATE(order_date) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(orderStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setOrderRevenue(rs.getDouble("order_rev"));
                s.setAverageOrderValue(rs.getDouble("avg_order"));
                s.setPendingOrders(rs.getInt("pending"));
                periodOrdersCompleted = rs.getInt("completed");
                s.setCompletedOrders(periodOrdersCompleted);
                s.setCancelledOrders(rs.getInt("cancelled"));
                s.setRawOrderPending(rs.getInt("pending"));
                s.setRawOrderCompleted(rs.getInt("completed"));
                s.setRawOrderCancelled(rs.getInt("cancelled"));
            }
        }

        // ── 1E. Period food reservation stats ──
        int periodFoodResCompleted = 0;
        String foodResStatsSql =
                "SELECT " +
                        "  COALESCE(SUM(CASE WHEN status_of_order IS NULL " +
                        "     OR UPPER(TRIM(status_of_order)) IN ('PENDING','CONFIRMED') THEN 1 ELSE 0 END),0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Completed' THEN 1 ELSE 0 END),0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Cancelled' THEN 1 ELSE 0 END),0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Completed' THEN price ELSE 0 END),0) AS food_res_rev " +
                        "FROM reservation WHERE UPPER(type_of_reservation)='FOOD' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(foodResStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setPendingFoodReservations(rs.getInt("pending"));
                periodFoodResCompleted = rs.getInt("completed");
                s.setCompletedFoodReservations(periodFoodResCompleted);
                s.setCancelledFoodReservations(rs.getInt("cancelled"));
                s.setFoodReservationRevenue(rs.getDouble("food_res_rev"));
            }
        }

        // ── 1F. Period event reservation stats ──
        String eventResStatsSql =
                "SELECT " +
                        "  COUNT(*) AS total_res, " +
                        "  COALESCE(SUM(CASE WHEN status_of_order IS NULL " +
                        "     OR UPPER(TRIM(status_of_order)) IN ('PENDING','CONFIRMED') THEN 1 ELSE 0 END),0) AS pending, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Completed' THEN 1 ELSE 0 END),0) AS completed, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Cancelled' THEN 1 ELSE 0 END),0) AS cancelled, " +
                        "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Completed' THEN price ELSE 0 END),0) AS event_res_rev " +
                        "FROM reservation WHERE UPPER(type_of_reservation)!='FOOD' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(eventResStatsSql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                s.setTotalReservations(rs.getInt("total_res"));
                s.setPendingReservations(rs.getInt("pending"));
                s.setCompletedReservations(rs.getInt("completed"));
                s.setCancelledReservations(rs.getInt("cancelled"));
                s.setReservationRevenue(rs.getDouble("event_res_rev"));
            }
        }

        // ── 1G. All-time counts for Business Overview KPIs ──
        int allTimePending = 0, allTimeCompleted = 0, allTimeCancelled = 0;

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT " +
                             "  COALESCE(SUM(CASE WHEN status='Pending'   THEN 1 ELSE 0 END),0) AS p, " +
                             "  COALESCE(SUM(CASE WHEN status='Completed' THEN 1 ELSE 0 END),0) AS c, " +
                             "  COALESCE(SUM(CASE WHEN status='Cancelled' THEN 1 ELSE 0 END),0) AS x " +
                             "FROM orders")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                allTimePending   += rs.getInt("p");
                allTimeCompleted += rs.getInt("c");
                allTimeCancelled += rs.getInt("x");
            }
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT " +
                             "  COALESCE(SUM(CASE WHEN status_of_order IS NULL " +
                             "    OR UPPER(TRIM(status_of_order)) IN ('PENDING','CONFIRMED') THEN 1 ELSE 0 END),0) AS p, " +
                             "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Completed' THEN 1 ELSE 0 END),0) AS c, " +
                             "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Cancelled' THEN 1 ELSE 0 END),0) AS x " +
                             "FROM reservation WHERE UPPER(type_of_reservation)='FOOD'")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                allTimePending   += rs.getInt("p");
                allTimeCompleted += rs.getInt("c");
                allTimeCancelled += rs.getInt("x");
            }
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT " +
                             "  COALESCE(SUM(CASE WHEN status_of_order IS NULL " +
                             "    OR UPPER(TRIM(status_of_order)) IN ('PENDING','CONFIRMED') THEN 1 ELSE 0 END),0) AS p, " +
                             "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Completed' THEN 1 ELSE 0 END),0) AS c, " +
                             "  COALESCE(SUM(CASE WHEN TRIM(status_of_order)='Cancelled' THEN 1 ELSE 0 END),0) AS x " +
                             "FROM reservation WHERE UPPER(type_of_reservation)!='FOOD'")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                allTimePending   += rs.getInt("p");
                allTimeCompleted += rs.getInt("c");
                allTimeCancelled += rs.getInt("x");
            }
        }

        s.setAllTimePendingTotal(allTimePending);
        s.setAllTimeCompletedTotal(allTimeCompleted);
        s.setAllTimeCancelledTotal(allTimeCancelled);

        // ── 1H. Combine period counts ──
        s.setPendingOrders(s.getPendingOrders() + s.getPendingFoodReservations());
        s.setCompletedOrders(periodOrdersCompleted + periodFoodResCompleted);
        s.setCancelledOrders(s.getCancelledOrders() + s.getCancelledFoodReservations());
        s.setTotalOrders(s.getCompletedOrders());

        s.setFoodRevenue(s.getOrderRevenue() + s.getFoodReservationRevenue());
        s.setTotalRevenue(s.getFoodRevenue() + s.getReservationRevenue());

        return s;
    }

    public List<SalesReportModel.OrderSalesRow> getOrderSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT sale_date, " +
                        "  SUM(order_count) AS order_count, SUM(revenue) AS revenue, " +
                        "  SUM(regular_orders) AS regular_orders, SUM(food_res) AS food_res " +
                        "FROM (" +
                        "  SELECT DATE(order_date) AS sale_date, COUNT(*) AS order_count, " +
                        "    COALESCE(SUM(total_amount),0) AS revenue, COUNT(*) AS regular_orders, 0 AS food_res " +
                        "  FROM orders WHERE status='Completed' AND DATE(order_date) BETWEEN ? AND ? " +
                        "  GROUP BY DATE(order_date) " +
                        "  UNION ALL " +
                        "  SELECT CAST(SUBSTRING(date,1,10) AS DATE) AS sale_date, COUNT(*) AS order_count, " +
                        "    COALESCE(SUM(price),0) AS revenue, 0 AS regular_orders, COUNT(*) AS food_res " +
                        "  FROM reservation WHERE UPPER(type_of_reservation)='FOOD' " +
                        "  AND status_of_order='Completed' " +
                        "  AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY CAST(SUBSTRING(date,1,10) AS DATE) " +
                        ") combined GROUP BY sale_date ORDER BY sale_date DESC";

        List<SalesReportModel.OrderSalesRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.OrderSalesRow(
                        rs.getString("sale_date"), rs.getInt("order_count"),
                        rs.getDouble("revenue"), rs.getInt("regular_orders"),
                        rs.getInt("food_res")));
            }
        }
        return list;
    }

    public List<SalesReportModel.ReservationSalesRow> getReservationSalesReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT COALESCE(NULLIF(TRIM(package_name),''),'Unknown Package') AS pkg_name, " +
                        "  COUNT(*) AS bookings, COALESCE(SUM(price),0) AS revenue " +
                        "FROM reservation WHERE UPPER(type_of_reservation)!='FOOD' " +
                        "AND status_of_order='Completed' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(package_name),''),'Unknown Package') " +
                        "ORDER BY revenue DESC";

        List<SalesReportModel.ReservationSalesRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ReservationSalesRow(
                        rs.getString("pkg_name"), rs.getInt("bookings"), rs.getDouble("revenue")));
            }
        }
        return list;
    }

    public List<SalesReportModel.CombinedRevenueRow> getCombinedRevenue(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        List<SalesReportModel.CombinedRevenueRow> list = new ArrayList<>();
        double orderRev = 0, foodResRev = 0, eventResRev = 0;

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount),0) FROM orders " +
                             "WHERE status='Completed' AND DATE(order_date) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) orderRev = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResRev = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)!='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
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

    public List<SalesReportModel.ProductPerformanceRow> getProductPerformance(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        ensureReservationFoodItemsTable();

        String sql =
                "SELECT food_name, SUM(qty_sold) AS qty_sold, SUM(revenue) AS revenue " +
                        "FROM (" +
                        "  SELECT od.food_name, SUM(od.quantity) AS qty_sold, " +
                        "    COALESCE(SUM(od.subtotal),0) AS revenue " +
                        "  FROM order_details od " +
                        "  INNER JOIN orders o ON od.order_id = o.id " +
                        "  WHERE o.status='Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  GROUP BY od.food_name " +
                        "  UNION ALL " +
                        "  SELECT rfi.food_name, SUM(rfi.quantity) AS qty_sold, " +
                        "    COALESCE(SUM(rfi.quantity * rfi.price),0) AS revenue " +
                        "  FROM reservation_food_items rfi " +
                        "  INNER JOIN reservation r ON rfi.reservation_id = r.id " +
                        "  WHERE r.status_of_order='Completed' " +
                        "  AND UPPER(r.type_of_reservation)='FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY rfi.food_name " +
                        ") combined " +
                        "GROUP BY food_name ORDER BY qty_sold DESC LIMIT 20";

        List<SalesReportModel.ProductPerformanceRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.ProductPerformanceRow(
                        rs.getString("food_name"), rs.getInt("qty_sold"), rs.getDouble("revenue")));
            }
        }
        return list;
    }

    public List<SalesReportModel.PaymentMethodRow> getPaymentMethodReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT COALESCE(NULLIF(TRIM(payment_method),''),'Cash') AS payment_method, " +
                        "  COALESCE(SUM(total_amount),0) AS revenue, COUNT(*) AS txn_count " +
                        "FROM orders WHERE status='Completed' AND DATE(order_date) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(payment_method),''),'Cash') ORDER BY revenue DESC";

        List<SalesReportModel.PaymentMethodRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.PaymentMethodRow(
                        rs.getString("payment_method"), rs.getDouble("revenue"), rs.getInt("txn_count")));
            }
        }
        return list;
    }

    public List<SalesReportModel.IngredientCostRow> getIngredientCostReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        ensureReservationFoodItemsTable();

        String sql =
                "SELECT ingredient_name, SUM(used_qty) AS used_qty, unit, SUM(total_cost) AS total_cost " +
                        "FROM (" +
                        "  SELECT i.ingredient_name, " +
                        "    COALESCE(SUM(mi.quantity_required * od.quantity),0) AS used_qty, i.unit, " +
                        "    COALESCE(SUM((i.price / NULLIF(i.price_quantity,0)) * mi.quantity_required * od.quantity),0) AS total_cost " +
                        "  FROM order_details od " +
                        "  INNER JOIN orders o ON od.order_id = o.id " +
                        "  INNER JOIN menu_ingredients mi ON mi.food_id = od.food_id " +
                        "  INNER JOIN inventory i ON i.id = mi.inventory_id " +
                        "  WHERE o.status='Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  GROUP BY i.ingredient_name, i.unit " +
                        "  UNION ALL " +
                        "  SELECT i.ingredient_name, " +
                        "    COALESCE(SUM(mi.quantity_required * rfi.quantity),0) AS used_qty, i.unit, " +
                        "    COALESCE(SUM((i.price / NULLIF(i.price_quantity,0)) * mi.quantity_required * rfi.quantity),0) AS total_cost " +
                        "  FROM reservation_food_items rfi " +
                        "  INNER JOIN reservation r ON rfi.reservation_id = r.id " +
                        "  INNER JOIN menu_ingredients mi ON mi.food_id = rfi.food_id " +
                        "  INNER JOIN inventory i ON i.id = mi.inventory_id " +
                        "  WHERE r.status_of_order='Completed' " +
                        "  AND UPPER(r.type_of_reservation)='FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY i.ingredient_name, i.unit " +
                        ") combined " +
                        "GROUP BY ingredient_name, unit ORDER BY total_cost DESC";

        List<SalesReportModel.IngredientCostRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.IngredientCostRow(
                        rs.getString("ingredient_name"), rs.getDouble("used_qty"),
                        rs.getString("unit"), rs.getDouble("total_cost")));
            }
        }
        return list;
    }

    // ════════════════════════════════════════════════════════════════════════
    // ★ FIXED: Packaging cost now mirrors getIngredientCostReport() exactly.
    //
    // Before: this only queried order_packaging (regular POS orders), which
    // means it completely ignored packaging used in completed food
    // reservations (stored separately in reservation_packaging). The
    // "Packaging Cost" tab and Gross Profit were both silently understating
    // packaging spend for any business that took food reservations.
    //
    // Now it UNIONs:
    //   1. order_packaging   → packaging selected on regular POS orders
    //   2. reservation_packaging → packaging selected on food reservations,
    //      filtered to only rows where status_of_order='Completed' (so it
    //      lines up with when stock is actually deducted — see
    //      HomeController.deductPackagingForFoodReservation()).
    // ════════════════════════════════════════════════════════════════════════
    public List<SalesReportModel.PackagingCostRow> getPackagingCostReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        ensureReservationPackagingTable();

        String sql =
                "SELECT packaging_name, SUM(used_qty) AS used_qty, unit, SUM(total_cost) AS total_cost " +
                        "FROM (" +
                        "  SELECT p.packaging_name, " +
                        "    COALESCE(SUM(op.quantity),0) AS used_qty, p.unit, " +
                        "    COALESCE(SUM(op.quantity * (p.price / NULLIF(p.price_quantity, 0))),0) AS total_cost " +
                        "  FROM order_packaging op " +
                        "  INNER JOIN orders o ON op.order_id = o.id " +
                        "  INNER JOIN packaging p ON p.id = op.packaging_id " +
                        "  WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  GROUP BY p.packaging_name, p.unit " +
                        "  UNION ALL " +
                        "  SELECT p.packaging_name, " +
                        "    COALESCE(SUM(rp.quantity),0) AS used_qty, p.unit, " +
                        "    COALESCE(SUM(rp.quantity * (p.price / NULLIF(p.price_quantity, 0))),0) AS total_cost " +
                        "  FROM reservation_packaging rp " +
                        "  INNER JOIN reservation r ON rp.reservation_id = r.id " +
                        "  INNER JOIN packaging p ON p.id = rp.packaging_id " +
                        "  WHERE r.status_of_order = 'Completed' " +
                        "  AND UPPER(r.type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "  GROUP BY p.packaging_name, p.unit " +
                        ") combined " +
                        "GROUP BY packaging_name, unit ORDER BY total_cost DESC";

        List<SalesReportModel.PackagingCostRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate));
            ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new SalesReportModel.PackagingCostRow(
                        rs.getString("packaging_name"),
                        rs.getDouble("used_qty"),
                        rs.getString("unit"),
                        rs.getDouble("total_cost")));
            }
        }
        return list;
    }

    public SalesReportModel.GrossProfit getGrossProfit(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        SalesReportModel.GrossProfit gp = new SalesReportModel.GrossProfit();

        double orderRev = 0, foodResRev = 0, eventResRev = 0;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(total_amount),0) FROM orders " +
                             "WHERE status='Completed' AND DATE(order_date) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) orderRev = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) foodResRev = rs.getDouble(1);
        }
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(SUM(price),0) FROM reservation " +
                             "WHERE UPPER(type_of_reservation)!='FOOD' AND status_of_order='Completed' " +
                             "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ?")) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) eventResRev = rs.getDouble(1);
        }
        gp.setRevenue(orderRev + foodResRev + eventResRev);

        ensureReservationFoodItemsTable();
        ensureReservationPackagingTable();

        String ingCostSql =
                "SELECT COALESCE(SUM(cost),0) FROM (" +
                        "  SELECT SUM((i.price / NULLIF(i.price_quantity,0)) * mi.quantity_required * od.quantity) AS cost " +
                        "  FROM order_details od " +
                        "  INNER JOIN orders o ON od.order_id=o.id " +
                        "  INNER JOIN menu_ingredients mi ON mi.food_id=od.food_id " +
                        "  INNER JOIN inventory i ON i.id=mi.inventory_id " +
                        "  WHERE o.status='Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT SUM((i.price / NULLIF(i.price_quantity,0)) * mi.quantity_required * rfi.quantity) AS cost " +
                        "  FROM reservation_food_items rfi " +
                        "  INNER JOIN reservation r ON rfi.reservation_id=r.id " +
                        "  INNER JOIN menu_ingredients mi ON mi.food_id=rfi.food_id " +
                        "  INNER JOIN inventory i ON i.id=mi.inventory_id " +
                        "  WHERE r.status_of_order='Completed' AND UPPER(r.type_of_reservation)='FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        ") t";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(ingCostSql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) gp.setIngredientCost(rs.getDouble(1));
        }

        // ════════════════════════════════════════════════════════════════════
        // ★ FIXED: packaging cost in gross profit now also includes food
        // reservation packaging (reservation_packaging), not just
        // order_packaging. Same UNION pattern as ingredient cost above.
        // ════════════════════════════════════════════════════════════════════
        String pkgCostSql =
                "SELECT COALESCE(SUM(cost),0) FROM (" +
                        "  SELECT SUM(op.quantity * (p.price / NULLIF(p.price_quantity, 0))) AS cost " +
                        "  FROM order_packaging op " +
                        "  INNER JOIN orders o ON op.order_id = o.id " +
                        "  INNER JOIN packaging p ON p.id = op.packaging_id " +
                        "  WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT SUM(rp.quantity * (p.price / NULLIF(p.price_quantity, 0))) AS cost " +
                        "  FROM reservation_packaging rp " +
                        "  INNER JOIN reservation r ON rp.reservation_id = r.id " +
                        "  INNER JOIN packaging p ON p.id = rp.packaging_id " +
                        "  WHERE r.status_of_order = 'Completed' AND UPPER(r.type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        ") t";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(pkgCostSql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) gp.setPackagingCost(rs.getDouble(1));
        }

        double profit = gp.getRevenue() - gp.getIngredientCost() - gp.getPackagingCost();
        gp.setGrossProfit(profit);
        gp.setGrossMarginPercent(
                gp.getRevenue() > 0 ? (profit / gp.getRevenue()) * 100.0 : 0.0);
        return gp;
    }

    public List<SalesReportModel.ReservationStatusRow> getReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT COALESCE(NULLIF(TRIM(status_of_order),''),'Pending') AS status, COUNT(*) AS cnt " +
                        "FROM reservation WHERE UPPER(type_of_reservation)!='FOOD' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order),''),'Pending') ORDER BY cnt DESC";

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next())
                list.add(new SalesReportModel.ReservationStatusRow(
                        rs.getString("status"), rs.getInt("cnt")));
        }
        return list;
    }

    public List<SalesReportModel.ReservationStatusRow> getFoodReservationStatusReport(
            LocalDate startDate, LocalDate endDate) throws SQLException {

        String sql =
                "SELECT COALESCE(NULLIF(TRIM(status_of_order),''),'Pending') AS status, COUNT(*) AS cnt " +
                        "FROM reservation WHERE UPPER(type_of_reservation)='FOOD' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) BETWEEN ? AND ? " +
                        "GROUP BY COALESCE(NULLIF(TRIM(status_of_order),''),'Pending') ORDER BY cnt DESC";

        List<SalesReportModel.ReservationStatusRow> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            while (rs.next())
                list.add(new SalesReportModel.ReservationStatusRow(
                        rs.getString("status"), rs.getInt("cnt")));
        }
        return list;
    }

    public List<SalesReportModel.MonthlyTrendRow> getMonthlyTrendReport() throws SQLException {

        String ordersSql =
                "SELECT TO_CHAR(DATE_TRUNC('month',order_date),'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(total_amount),0) AS revenue FROM orders " +
                        "WHERE status='Completed' " +
                        "AND order_date >= DATE_TRUNC('month',CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month',order_date) ORDER BY DATE_TRUNC('month',order_date)";

        String foodResSql =
                "SELECT TO_CHAR(DATE_TRUNC('month',CAST(SUBSTRING(date,1,10) AS DATE)),'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(price),0) AS revenue FROM reservation " +
                        "WHERE UPPER(type_of_reservation)='FOOD' AND status_of_order='Completed' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) >= DATE_TRUNC('month',CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month',CAST(SUBSTRING(date,1,10) AS DATE)) ORDER BY mo";

        String eventResSql =
                "SELECT TO_CHAR(DATE_TRUNC('month',CAST(SUBSTRING(date,1,10) AS DATE)),'YYYY-MM') AS mo, " +
                        "  COALESCE(SUM(price),0) AS revenue FROM reservation " +
                        "WHERE UPPER(type_of_reservation)!='FOOD' AND status_of_order='Completed' " +
                        "AND CAST(SUBSTRING(date,1,10) AS DATE) >= DATE_TRUNC('month',CURRENT_DATE) - INTERVAL '11 months' " +
                        "GROUP BY DATE_TRUNC('month',CAST(SUBSTRING(date,1,10) AS DATE)) ORDER BY mo";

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
            LocalDate mo = now.minusMonths(i).withDayOfMonth(1);
            String key   = String.format("%04d-%02d", mo.getYear(), mo.getMonthValue());
            String label = mo.getMonth().getDisplayName(
                    java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
                    + " " + mo.getYear();
            list.add(new SalesReportModel.MonthlyTrendRow(
                    label,
                    ordersMap.getOrDefault(key, 0.0),
                    foodResMap.getOrDefault(key, 0.0),
                    eventResMap.getOrDefault(key, 0.0)));
        }
        return list;
    }

    public double getTotalIngredientCost(LocalDate startDate, LocalDate endDate) throws SQLException {
        ensureReservationFoodItemsTable();
        String sql =
                "SELECT COALESCE(SUM(cost),0) FROM (" +
                        "  SELECT SUM((i.price / NULLIF(i.price_quantity,0)) * mi.quantity_required * od.quantity) AS cost " +
                        "  FROM order_details od INNER JOIN orders o ON od.order_id=o.id " +
                        "  INNER JOIN menu_ingredients mi ON mi.food_id=od.food_id " +
                        "  INNER JOIN inventory i ON i.id=mi.inventory_id " +
                        "  WHERE o.status='Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT SUM((i.price / NULLIF(i.price_quantity,0)) * mi.quantity_required * rfi.quantity) AS cost " +
                        "  FROM reservation_food_items rfi INNER JOIN reservation r ON rfi.reservation_id=r.id " +
                        "  INNER JOIN menu_ingredients mi ON mi.food_id=rfi.food_id " +
                        "  INNER JOIN inventory i ON i.id=mi.inventory_id " +
                        "  WHERE r.status_of_order='Completed' AND UPPER(r.type_of_reservation)='FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        ") t";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }

    /**
     * ★ FIXED: now includes both order_packaging and reservation_packaging,
     * matching getPackagingCostReport() / getGrossProfit() above.
     */
    public double getTotalPackagingCost(LocalDate startDate, LocalDate endDate) throws SQLException {
        ensureReservationPackagingTable();
        String sql =
                "SELECT COALESCE(SUM(cost),0) FROM (" +
                        "  SELECT SUM(op.quantity * (p.price / NULLIF(p.price_quantity, 0))) AS cost " +
                        "  FROM order_packaging op " +
                        "  INNER JOIN orders o ON op.order_id = o.id " +
                        "  INNER JOIN packaging p ON p.id = op.packaging_id " +
                        "  WHERE o.status = 'Completed' AND DATE(o.order_date) BETWEEN ? AND ? " +
                        "  UNION ALL " +
                        "  SELECT SUM(rp.quantity * (p.price / NULLIF(p.price_quantity, 0))) AS cost " +
                        "  FROM reservation_packaging rp " +
                        "  INNER JOIN reservation r ON rp.reservation_id = r.id " +
                        "  INNER JOIN packaging p ON p.id = rp.packaging_id " +
                        "  WHERE r.status_of_order = 'Completed' AND UPPER(r.type_of_reservation) = 'FOOD' " +
                        "  AND CAST(SUBSTRING(r.date,1,10) AS DATE) BETWEEN ? AND ? " +
                        ") t";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate)); ps.setDate(2, Date.valueOf(endDate));
            ps.setDate(3, Date.valueOf(startDate)); ps.setDate(4, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }
}