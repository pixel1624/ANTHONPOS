package com.example.orderingsystem.Reservation;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ReservationDAO {

    public boolean addReservation(String name, String contact, String type,
                                  String date, int orderPackage, int totalGuests,
                                  String address, String paymentMethod, String notes,
                                  String packageName, double price, String customOrder,
                                  String paymentType, double amountPaid, double balance) {

        String sql = "INSERT INTO Reservation (NAME_OF_CLIENT, CONTACT_NUMBER, TYPE_OF_RESERVATION, " +
                "DATE, ORDER_PACKAGE, TOTAL_GUESTS, ADDRESS, PAYMENT_METHOD, NOTES, " +
                "PACKAGE_NAME, PRICE, CUSTOM_ORDER, PAYMENT_TYPE, AMOUNT_PAID, BALANCE) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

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
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}