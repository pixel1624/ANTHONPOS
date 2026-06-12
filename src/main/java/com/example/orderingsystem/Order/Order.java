package com.example.orderingsystem.Order;

import java.time.LocalDateTime;
import java.util.List;

public class Order {

    private int id;
    private String customerName;
    private LocalDateTime orderDate;
    private double totalAmount;
    private String status;
    private List<OrderDetail> orderDetails;
    private String notes;

    public Order(int id, String customerName, LocalDateTime orderDate,
                 double totalAmount, String status, String notes) {
        this.id           = id;
        this.customerName = customerName;
        this.orderDate    = orderDate;
        this.totalAmount  = totalAmount;
        this.status       = status;
        this.notes        = notes;
    }

    public int getId()                         { return id; }
    public String getCustomerName()            { return customerName; }
    public LocalDateTime getOrderDate()        { return orderDate; }
    public double getTotalAmount()             { return totalAmount; }
    public String getStatus()                  { return status; }
    public List<OrderDetail> getOrderDetails() { return orderDetails; }
    public String getNotes()                   { return notes; }

    public void setStatus(String status) { this.status = status; }
    public void setNotes(String notes)   { this.notes = notes; }
}