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

    // Payment fields
    private String paymentMethod;
    private String gcashReference;
    private double amountReceived;
    private double changeAmount;

    public Order(int id, String customerName, LocalDateTime orderDate,
                 double totalAmount, String status, String notes) {
        this.id           = id;
        this.customerName = customerName;
        this.orderDate    = orderDate;
        this.totalAmount  = totalAmount;
        this.status       = status;
        this.notes        = notes;
    }

    public Order(int id, String customerName, LocalDateTime orderDate,
                 double totalAmount, String status, String notes,
                 String paymentMethod, String gcashReference,
                 double amountReceived, double changeAmount) {
        this.id             = id;
        this.customerName   = customerName;
        this.orderDate      = orderDate;
        this.totalAmount    = totalAmount;
        this.status         = status;
        this.notes          = notes;
        this.paymentMethod  = paymentMethod;
        this.gcashReference = gcashReference;
        this.amountReceived = amountReceived;
        this.changeAmount   = changeAmount;
    }

    public int getId()                         { return id; }
    public String getCustomerName()            { return customerName; }
    public LocalDateTime getOrderDate()        { return orderDate; }
    public double getTotalAmount()             { return totalAmount; }
    public String getStatus()                  { return status; }
    public List<OrderDetail> getOrderDetails() { return orderDetails; }
    public String getNotes()                   { return notes; }
    public String getPaymentMethod()           { return paymentMethod; }
    public String getGcashReference()          { return gcashReference; }
    public double getAmountReceived()          { return amountReceived; }
    public double getChangeAmount()            { return changeAmount; }

    public void setStatus(String status)               { this.status = status; }
    public void setNotes(String notes)                 { this.notes = notes; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public void setGcashReference(String gcashReference) { this.gcashReference = gcashReference; }
    public void setAmountReceived(double amountReceived) { this.amountReceived = amountReceived; }
    public void setChangeAmount(double changeAmount)   { this.changeAmount = changeAmount; }
}