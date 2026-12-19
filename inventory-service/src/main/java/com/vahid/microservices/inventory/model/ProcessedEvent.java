package com.vahid.microservices.inventory.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
// رویدادهای مصرف‌شده: اگر RabbitMQ یک رویداد را دوبار تحویل داد، بار دوم نادیده گرفته می‌شود.
@Entity @Table(name = "processed_events")
public class ProcessedEvent {
    @Id private String eventId;
    private LocalDateTime processedAt = LocalDateTime.now();
    protected ProcessedEvent() {}
    public ProcessedEvent(String eventId) { this.eventId = eventId; }
    public String getEventId() { return eventId; }
}
