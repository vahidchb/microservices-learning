package com.vahid.microservices.inventory.listener;
import com.vahid.microservices.inventory.config.RabbitConfig;
import com.vahid.microservices.inventory.messaging.BankEvent;
import com.vahid.microservices.inventory.service.InventoryService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import java.util.UUID;
@Component
public class InventoryListener {
    private final InventoryService service;
    private final RabbitTemplate rabbit;
    public InventoryListener(InventoryService service, RabbitTemplate rabbit) {
        this.service = service; this.rabbit = rabbit;
    }
    @RabbitListener(queues = "inventory.order-created")
    public void onOrderCreated(BankEvent event) {
        boolean ok = service.reserve(event);
        var next = new BankEvent(UUID.randomUUID().toString(), event.orderId(), event.accountId(),
            event.productId(), event.quantity(), event.totalAmount(),
            ok ? null : "موجودی کافی نیست");
        rabbit.convertAndSend(RabbitConfig.EXCHANGE,
            ok ? RabbitConfig.STOCK_RESERVED : RabbitConfig.STOCK_FAILED, next);
    }
    @RabbitListener(queues = "inventory.payment-completed")
    public void onPaymentCompleted(BankEvent event) { service.confirm(event); }
    @RabbitListener(queues = "inventory.payment-failed")
    public void onPaymentFailed(BankEvent event) { service.release(event); }
}
