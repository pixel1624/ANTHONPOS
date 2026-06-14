package com.example.orderingsystem.Inventory;

import javafx.beans.property.*;

public class Ingredient {

    private final IntegerProperty id;
    private final StringProperty  name;
    private final DoubleProperty  quantity;
    private final StringProperty  unit;
    private final DoubleProperty  price;
    private final DoubleProperty  lowStockThreshold;
    private final StringProperty  category;   // ← NEW

    public Ingredient(int id, String name, double quantity, String unit,
                      double price, double lowStockThreshold, String category) {
        this.id               = new SimpleIntegerProperty(id);
        this.name             = new SimpleStringProperty(name);
        this.quantity         = new SimpleDoubleProperty(quantity);
        this.unit             = new SimpleStringProperty(unit);
        this.price            = new SimpleDoubleProperty(price);
        this.lowStockThreshold = new SimpleDoubleProperty(lowStockThreshold);
        this.category         = new SimpleStringProperty(category != null ? category : "");
    }

    /** Legacy constructor — category defaults to empty. */
    public Ingredient(int id, String name, double quantity, String unit,
                      double price, double lowStockThreshold) {
        this(id, name, quantity, unit, price, lowStockThreshold, "");
    }

    public int getId()                          { return id.get(); }
    public IntegerProperty idProperty()         { return id; }

    public String getName()                     { return name.get(); }
    public void setName(String v)               { name.set(v); }
    public StringProperty nameProperty()        { return name; }

    public double getQuantity()                 { return quantity.get(); }
    public void setQuantity(double v)           { quantity.set(v); }
    public DoubleProperty quantityProperty()    { return quantity; }

    public String getUnit()                     { return unit.get(); }
    public void setUnit(String v)               { unit.set(v); }
    public StringProperty unitProperty()        { return unit; }

    public double getPrice()                    { return price.get(); }
    public void setPrice(double v)              { price.set(v); }
    public DoubleProperty priceProperty()       { return price; }

    public double getLowStockThreshold()              { return lowStockThreshold.get(); }
    public void setLowStockThreshold(double v)        { lowStockThreshold.set(v); }
    public DoubleProperty lowStockThresholdProperty() { return lowStockThreshold; }

    public String getCategory()                 { return category.get(); }
    public void setCategory(String v)           { category.set(v != null ? v : ""); }
    public StringProperty categoryProperty()    { return category; }

    public boolean isLowStock() {
        return quantity.get() <= lowStockThreshold.get();
    }
}
