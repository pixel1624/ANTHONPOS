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

    // NEW fields
    private String phoneNumber;
    private String location;
    private String deliveryTime;
    private boolean delivered;

    // Invoice number (separate from the numeric Order ID)
    private String invoiceNumber;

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

    public Order(int id, String customerName, LocalDateTime orderDate,
                 double totalAmount, String status, String notes,
                 String paymentMethod, String gcashReference,
                 double amountReceived, double changeAmount,
                 String phoneNumber, String location, String deliveryTime,
                 boolean delivered) {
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
        this.phoneNumber    = phoneNumber;
        this.location       = location;
        this.deliveryTime   = deliveryTime;
        this.delivered      = delivered;
    }

    // NEW: full constructor including invoiceNumber
    public Order(int id, String customerName, LocalDateTime orderDate,
                 double totalAmount, String status, String notes,
                 String paymentMethod, String gcashReference,
                 double amountReceived, double changeAmount,
                 String phoneNumber, String location, String deliveryTime,
                 boolean delivered, String invoiceNumber) {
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
        this.phoneNumber    = phoneNumber;
        this.location       = location;
        this.deliveryTime   = deliveryTime;
        this.delivered      = delivered;
        this.invoiceNumber  = invoiceNumber;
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
    public String getPhoneNumber()             { return phoneNumber; }
    public String getLocation()                { return location; }
    public String getDeliveryTime()            { return deliveryTime; }
    public boolean isDelivered()               { return delivered; }
    public String getInvoiceNumber()           { return invoiceNumber; }

    public void setStatus(String status)                     { this.status = status; }
    public void setCustomerName(String customerName)         { this.customerName = customerName; }
    public void setNotes(String notes)                       { this.notes = notes; }
    public void setPaymentMethod(String paymentMethod)       { this.paymentMethod = paymentMethod; }
    public void setGcashReference(String gcashReference)     { this.gcashReference = gcashReference; }
    public void setAmountReceived(double amountReceived)     { this.amountReceived = amountReceived; }
    public void setChangeAmount(double changeAmount)         { this.changeAmount = changeAmount; }
    public void setPhoneNumber(String phoneNumber)           { this.phoneNumber = phoneNumber; }
    public void setLocation(String location)                 { this.location = location; }
    public void setDeliveryTime(String deliveryTime)         { this.deliveryTime = deliveryTime; }
    public void setDelivered(boolean delivered)              { this.delivered = delivered; }
    public void setInvoiceNumber(String invoiceNumber)       { this.invoiceNumber = invoiceNumber; }
}