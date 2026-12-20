package com.vahid.microservices.payment.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
// Outbox: رویداد اول در همان تراکنش دیتابیسِ تغییر وضعیت ذخیره می‌شود،
// بعد OutboxRelay آن را به RabbitMQ می‌فرستد. این‌طوری حالت «دیتابیس ذخیره شد
// ولی پیام نرفت» پیش نمی‌آید. اگر relay دوبار فرستاد، مصرف‌کننده با eventId تکراری را حذف می‌کند.
@Entity @Table(name = "outbox_events")
public class OutboxEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true, nullable = false) private String eventId;
    private String routingKey;
    private Long orderId;
    private String username;
    private Long productId;
    private int quantity;
    private long totalAmount;
    private String reason;
    private boolean sent;
    private LocalDateTime createdAt = LocalDateTime.now();
    protected OutboxEvent() {}
    public OutboxEvent(String eventId, String routingKey, Long orderId, String username,
                       Long productId, int quantity, long totalAmount, String reason) {
        this.eventId = eventId; this.routingKey = routingKey; this.orderId = orderId;
        this.username = username; this.productId = productId; this.quantity = quantity;
        this.totalAmount = totalAmount; this.reason = reason;
    }
    public String getEventId() { return eventId; }
    public String getRoutingKey() { return routingKey; }
    public Long getOrderId() { return orderId; }
    public String getUsername() { return username; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public long getTotalAmount() { return totalAmount; }
    public String getReason() { return reason; }
    public boolean isSent() { return sent; }
    public void markSent() { this.sent = true; }
}
