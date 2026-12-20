package com.vahid.microservices.payment.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
// پرداخت یک سفارش. orderId و idempotencyKey یکتا هستند تا پرداخت دوبار انجام نشود.
// صاحب سفارش (username) از رویداد می‌آید؛ accountId حسابی است که payment هنگام پرداخت
// به‌عنوان حساب پیش‌فرض او حل کرده و پول از آن کم شده است (قبل از حل، خالی است).
@Entity @Table(name = "payments")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true, nullable = false) private Long orderId;
    private String username;
    private Long accountId;
    private long amount;
    private String status; // COMPLETED یا FAILED
    private String failureReason;
    @Column(unique = true, nullable = false) private String idempotencyKey;
    private LocalDateTime createdAt = LocalDateTime.now();
    protected Payment() {}
    public Payment(Long orderId, String username, long amount, String idempotencyKey) {
        this.orderId = orderId; this.username = username; this.amount = amount;
        this.idempotencyKey = idempotencyKey; this.status = "PENDING";
    }
    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getUsername() { return username; }
    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }
    public long getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setStatus(String status) { this.status = status; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}
