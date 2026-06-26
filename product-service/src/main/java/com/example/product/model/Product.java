package com.example.product.model;

public class Product {
    private String id;
    private String name;
    private String category;
    private double price;
    private int stockLevel;

    public Product() {}

    public Product(String id, String name, String category, double price, int stockLevel) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.stockLevel = stockLevel;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
    public int getStockLevel() { return stockLevel; }
    public void setStockLevel(int stockLevel) { this.stockLevel = stockLevel; }
}
