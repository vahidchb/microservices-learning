package com.vahid.microservices.payment.messaging;
import com.vahid.microservices.payment.config.RabbitConfig;
import com.vahid.microservices.payment.repository.OutboxEventRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
// فرستنده‌ی Outbox: هر ثانیه رویدادهای نفرستاده را به RabbitMQ می‌فرستد و علامت می‌زند.
@Component
public class OutboxRelay {
    private final OutboxEventRepository outbox;
    private final RabbitTemplate rabbit;
    public OutboxRelay(OutboxEventRepository outbox, RabbitTemplate rabbit) {
        this.outbox = outbox; this.rabbit = rabbit;
    }
    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void relay() {
        for (var e : outbox.findTop50BySentFalseOrderByIdAsc()) {
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, e.getRoutingKey(),
                new BankEvent(e.getEventId(), e.getOrderId(), e.getAccountId(), e.getProductId(),
                    e.getQuantity(), e.getTotalAmount(), e.getReason()));
            e.markSent();
        }
    }
}
