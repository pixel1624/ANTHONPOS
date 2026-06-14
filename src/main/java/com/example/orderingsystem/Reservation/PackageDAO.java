package com.example.orderingsystem.Reservation;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PackageDAO {

    public static class Package {
        public int id;
        public String packageName;
        public double price;
        public String dishCount;
        public String description;
        public int maxGuests;

        public Package(int id, String packageName, double price,
                       String dishCount, String description, int maxGuests) {
            this.id          = id;
            this.packageName = packageName;
            this.price       = price;
            this.dishCount   = dishCount;
            this.description = description;
            this.maxGuests   = maxGuests;
        }
    }

    public static List<Package> getAllPackages() {
        List<Package> list = new ArrayList<>();
        String sql = "SELECT * FROM packages ORDER BY price ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Package(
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
        }
        return list;
    }

    public static boolean addPackage(String name, double price,
                                     String dishCount, String description, int maxGuests) {
        String sql = "INSERT INTO packages (package_name, price, dish_count, description, max_guests) " +
                "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setDouble(2, price);
            stmt.setString(3, dishCount);
            stmt.setString(4, description);
            stmt.setInt(5, maxGuests);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static boolean updatePackage(int id, String name, double price,
                                        String dishCount, String description, int maxGuests) {
        String sql = "UPDATE packages SET package_name=?, price=?, dish_count=?, " +
                "description=?, max_guests=? WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setDouble(2, price);
            stmt.setString(3, dishCount);
            stmt.setString(4, description);
            stmt.setInt(5, maxGuests);
            stmt.setInt(6, id);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static boolean deletePackage(int id) {
        String sql = "DELETE FROM packages WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}