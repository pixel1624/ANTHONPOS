package com.example.orderingsystem.Order;

public class OrderDetail {

    private int id;
    private int orderId;
    private int foodId;
    private String foodName;
    private int quantity;
    private double price;
    private double subtotal;

    public OrderDetail(int orderId, int foodId, String foodName, int quantity, double price) {
        this.orderId = orderId;
        this.foodId = foodId;
        this.foodName = foodName;
        this.quantity = quantity;
        this.price = price;
        this.subtotal = quantity * price;
    }

    public int getId() { return id; }
    public int getOrderId() { return orderId; }
    public int getFoodId() { return foodId; }
    public String getFoodName() { return foodName; }
    public int getQuantity() { return quantity; }
    public double getPrice() { return price; }
    public double getSubtotal() { return subtotal; }
}