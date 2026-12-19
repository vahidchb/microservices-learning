package com.vahid.microservices.order.listener;
import com.vahid.microservices.order.messaging.BankEvent;
import com.vahid.microservices.order.service.OrderService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
@Component
public class OrderListener {
    private final OrderService service;
    public OrderListener(OrderService service) { this.service = service; }
    @RabbitListener(queues = "order.payment-completed")
    public void onPaymentCompleted(BankEvent e) { service.onPaymentCompleted(e); }
    @RabbitListener(queues = "order.payment-failed")
    public void onPaymentFailed(BankEvent e) { service.onPaymentFailed(e); }
    @RabbitListener(queues = "order.stock-failed")
    public void onStockFailed(BankEvent e) { service.onStockFailed(e); }
}
