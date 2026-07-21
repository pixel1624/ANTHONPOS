package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;

public class FoodCostingDAO {

    public static class Costing {
        public double cookingPrice  = 0.0;
        public double equipmentDep  = 0.0;
        public double packagingCost = 0.0;
        public double miscCost      = 0.0;
        public double laborCost     = 0.0;
        public double markupPercent = 30.0; // sensible default
        public double taxPercent    = 0.0;  // optional — 0 means "no tax"
    }

    public static Costing getCosting(int foodId) {
        Costing c = new Costing();
        String sql = "SELECT cooking_price, equipment_dep, packaging_cost, misc_cost, " +
                "labor_cost, markup_percent, tax_percent " +
                "FROM food_costing WHERE food_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, foodId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                c.cookingPrice  = rs.getDouble("cooking_price");
                c.equipmentDep  = rs.getDouble("equipment_dep");
                c.packagingCost = rs.getDouble("packaging_cost");
                c.miscCost      = rs.getDouble("misc_cost");
                c.laborCost     = rs.getDouble("labor_cost");
                c.markupPercent = rs.getDouble("markup_percent");
                c.taxPercent    = rs.getDouble("tax_percent");
            }
            // If no row exists yet, Costing keeps its defaults (markup 30%, rest 0)
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return c;
    }

    public static boolean saveCosting(int foodId, double cookingPrice, double equipmentDep,
                                      double packagingCost, double miscCost, double laborCost,
                                      double markupPercent, double taxPercent) {
        String sql =
                "INSERT INTO food_costing " +
                        "(food_id, cooking_price, equipment_dep, packaging_cost, misc_cost, labor_cost, markup_percent, tax_percent) " +
                        "VALUES (?,?,?,?,?,?,?,?) " +
                        "ON CONFLICT (food_id) DO UPDATE SET " +
                        "cooking_price = EXCLUDED.cooking_price, " +
                        "equipment_dep = EXCLUDED.equipment_dep, " +
                        "packaging_cost = EXCLUDED.packaging_cost, " +
                        "misc_cost = EXCLUDED.misc_cost, " +
                        "labor_cost = EXCLUDED.labor_cost, " +
                        "markup_percent = EXCLUDED.markup_percent, " +
                        "tax_percent = EXCLUDED.tax_percent";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, foodId);
            ps.setDouble(2, cookingPrice);
            ps.setDouble(3, equipmentDep);
            ps.setDouble(4, packagingCost);
            ps.setDouble(5, miscCost);
            ps.setDouble(6, laborCost);
            ps.setDouble(7, markupPercent);
            ps.setDouble(8, taxPercent);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}