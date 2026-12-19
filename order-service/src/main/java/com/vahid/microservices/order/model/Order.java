package com.vahid.microservices.order.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
// سفارش. وضعیت Saga: PENDING یعنی در جریان، CONFIRMED یعنی پرداخت و موجودی قطعی شد،
// FAILED یعنی یک قدم شکست خورد و جبران انجام شد.
// idempotencyKey یکتا است: ثبت دوباره‌ی همان سفارش، سفارش دوم نمی‌سازد.
@Entity @Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long accountId;
    private Long productId;
    private int quantity;
    private long totalAmount;
    private String status;
    private String failureReason;
    @Column(unique = true, nullable = false) private String idempotencyKey;
    private LocalDateTime createdAt = LocalDateTime.now();
    @Version private long version;
    protected Order() {}
    public Order(Long accountId, Long productId, int quantity, long totalAmount, String idempotencyKey) {
        this.accountId = accountId; this.productId = productId; this.quantity = quantity;
        this.totalAmount = totalAmount; this.idempotencyKey = idempotencyKey; this.status = "PENDING";
    }
    public Long getId() { return id; }
    public Long getAccountId() { return accountId; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public long getTotalAmount() { return totalAmount; }
    public String getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setStatus(String status) { this.status = status; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}
