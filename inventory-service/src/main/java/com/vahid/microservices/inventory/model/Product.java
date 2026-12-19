package com.vahid.microservices.inventory.model;
import jakarta.persistence.*;
// کالا و موجودی. available یعنی قابل فروش، reserved یعنی برای سفارش در حال پرداخت کنار گذاشته شده.
@Entity @Table(name = "products")
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    private long price;
    private int availableStock;
    private int reservedStock;
    @Version private long version;
    protected Product() {}
    public Product(String name, long price, int availableStock) {
        this.name = name; this.price = price; this.availableStock = availableStock;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public long getPrice() { return price; }
    public int getAvailableStock() { return availableStock; }
    public int getReservedStock() { return reservedStock; }
    public void reserve(int q) { availableStock -= q; reservedStock += q; }
    public void release(int q) { availableStock += q; reservedStock -= q; }
    public void confirm(int q) { reservedStock -= q; }
}
