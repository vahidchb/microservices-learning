package com.vahid.microservices.payment.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
// پرداخت یک سفارش. orderId و idempotencyKey یکتا هستند تا پرداخت دوبار انجام نشود.
@Entity @Table(name = "payments")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true, nullable = false) private Long orderId;
    private Long accountId;
    private long amount;
    private String status; // COMPLETED یا FAILED
    private String failureReason;
    @Column(unique = true, nullable = false) private String idempotencyKey;
    private LocalDateTime createdAt = LocalDateTime.now();
    protected Payment() {}
    public Payment(Long orderId, Long accountId, long amount, String idempotencyKey) {
        this.orderId = orderId; this.accountId = accountId; this.amount = amount;
        this.idempotencyKey = idempotencyKey; this.status = "PENDING";
    }
    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getAccountId() { return accountId; }
    public long getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setStatus(String status) { this.status = status; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}
