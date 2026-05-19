package com.example.orderingsystem.AddFood;

public class MenuItem {

    private int    id;
    private String name;
    private double ingredientCost;   // auto-calculated from ingredients (for display only)
    private double sellingPrice;     // ACTUAL PRICE shown to customer
    private int    categoryId;

    public MenuItem(int id, String name, double ingredientCost, double sellingPrice, int categoryId) {
        this.id              = id;
        this.name            = name;
        this.ingredientCost  = ingredientCost;
        this.sellingPrice    = sellingPrice;
        this.categoryId      = categoryId;
    }

    // Getters
    public int getId()                   { return id; }
    public String getName()              { return name; }
    public double getIngredientCost()    { return ingredientCost; }
    public double getSellingPrice()      { return sellingPrice; }  // USE THIS IN ORDERING
    public int getCategoryId()           { return categoryId; }

    // Setters
    public void setIngredientCost(double ingredientCost) { this.ingredientCost = ingredientCost; }
    public void setSellingPrice(double sellingPrice)     { this.sellingPrice = sellingPrice; }
}
