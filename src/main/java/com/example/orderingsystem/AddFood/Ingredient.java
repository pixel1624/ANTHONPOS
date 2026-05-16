package com.example.orderingsystem.AddFood;

import javafx.beans.property.*;

public class Ingredient {

    private final IntegerProperty id       = new SimpleIntegerProperty();
    private final IntegerProperty foodId   = new SimpleIntegerProperty();
    private final StringProperty  name     = new SimpleStringProperty();
    private final StringProperty  quantity = new SimpleStringProperty();
    private final DoubleProperty  price    = new SimpleDoubleProperty();

    public Ingredient(int id, int foodId, String name, String quantity, double price) {
        this.id.set(id);
        this.foodId.set(foodId);
        this.name.set(name);
        this.quantity.set(quantity);
        this.price.set(price);
    }

    // ── id ──────────────────────────────────────────────
    public int getId()                   { return id.get(); }
    public IntegerProperty idProperty()  { return id; }

    // ── foodId ──────────────────────────────────────────
    public int getFoodId()                  { return foodId.get(); }
    public IntegerProperty foodIdProperty() { return foodId; }

    // ── name ────────────────────────────────────────────
    public String getName()                { return name.get(); }
    public void setName(String v)          { name.set(v); }
    public StringProperty nameProperty()   { return name; }

    // ── quantity ────────────────────────────────────────
    public String getQuantity()              { return quantity.get(); }
    public void setQuantity(String v)        { quantity.set(v); }
    public StringProperty quantityProperty() { return quantity; }

    // ── price ───────────────────────────────────────────
    public double getPrice()               { return price.get(); }
    public void setPrice(double v)         { price.set(v); }
    public DoubleProperty priceProperty()  { return price; }
}
