package com.vahid.microservices.order;

import com.vahid.microservices.order.client.DownstreamClient;
import com.vahid.microservices.order.model.Order;
import com.vahid.microservices.order.repository.OrderRepository;
import com.vahid.microservices.order.repository.OutboxEventRepository;
import com.vahid.microservices.order.repository.ProcessedEventRepository;
import com.vahid.microservices.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class OrderServiceTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final ProcessedEventRepository processed = mock(ProcessedEventRepository.class);
    private final DownstreamClient downstream = mock(DownstreamClient.class);
    private final PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    private final OrderService service = new OrderService(orders, outbox, processed, downstream, txManager);

    @Test
    void placeOrderReplayReturnsExistingOrder() {
        var existing = new Order("vahid", 2L, 1, 25000, "key-1");
        when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));
        assertSame(existing, service.placeOrder("vahid", 2L, 1, "key-1"));
        verify(downstream, never()).getProduct(any());
        verify(outbox, never()).save(any());
    }

    @Test
    void placeOrderWritesOrderAndOutboxInSameTransaction() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(orders.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        when(downstream.getProduct(2L)).thenReturn(
            new DownstreamClient.ProductView(2L, "ماوس", 25000, 50, 0));
        when(orders.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        Order order = service.placeOrder("vahid", 2L, 2, "key-2");
        org.junit.jupiter.api.Assertions.assertEquals(50000, order.getTotalAmount());
        org.junit.jupiter.api.Assertions.assertEquals("vahid", order.getUsername());
        // رویداد order.created فقط صاحب سفارش را دارد، نه شماره حساب.
        verify(outbox).save(argThat(e -> "vahid".equals(e.getUsername())
            && "order.created".equals(e.getRoutingKey())));
    }
}
