package com.vahid.microservices.payment.listener;
import com.vahid.microservices.payment.messaging.BankEvent;
import com.vahid.microservices.payment.service.PaymentService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
@Component
public class PaymentListener {
    private final PaymentService service;
    public PaymentListener(PaymentService service) { this.service = service; }
    @RabbitListener(queues = "payment.stock-reserved")
    public void onStockReserved(BankEvent e) { service.onStockReserved(e); }
}
