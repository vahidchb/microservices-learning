package com.vahid.microservices.inventory.model;
import jakarta.persistence.*;
// رزرو موجودی برای یک سفارش. orderId یکتا است: یک سفارش فقط یک رزرو دارد (Idempotency).
@Entity @Table(name = "reservations")
public class Reservation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true, nullable = false) private Long orderId;
    private Long productId;
    private int quantity;
    private String status; // RESERVED یا CONFIRMED یا RELEASED
    protected Reservation() {}
    public Reservation(Long orderId, Long productId, int quantity) {
        this.orderId = orderId; this.productId = productId; this.quantity = quantity; this.status = "RESERVED";
    }
    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
