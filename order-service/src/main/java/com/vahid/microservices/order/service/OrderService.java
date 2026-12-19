package com.vahid.microservices.order.service;
import com.vahid.microservices.order.client.DownstreamClient;
import com.vahid.microservices.order.config.RabbitConfig;
import com.vahid.microservices.order.messaging.BankEvent;
import com.vahid.microservices.order.model.Order;
import com.vahid.microservices.order.model.OutboxEvent;
import com.vahid.microservices.order.model.ProcessedEvent;
import com.vahid.microservices.order.repository.OrderRepository;
import com.vahid.microservices.order.repository.OutboxEventRepository;
import com.vahid.microservices.order.repository.ProcessedEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
@Service
public class OrderService {
    private final OrderRepository orders;
    private final OutboxEventRepository outbox;
    private final ProcessedEventRepository processed;
    private final DownstreamClient downstream;
    private final org.springframework.transaction.support.TransactionTemplate tx;
    public OrderService(OrderRepository orders, OutboxEventRepository outbox,
                        ProcessedEventRepository processed, DownstreamClient downstream,
                        org.springframework.transaction.PlatformTransactionManager txManager) {
        this.orders = orders; this.outbox = outbox; this.processed = processed; this.downstream = downstream;
        this.tx = new org.springframework.transaction.support.TransactionTemplate(txManager);
    }
    public List<Order> list() { return orders.findAllByOrderByIdDesc(); }
    // ثبت سفارش: قیمت از انبار خوانده می‌شود، سفارش و رویداد order.created
    // در یک تراکنش ذخیره می‌شوند (Outbox). Idempotency-Key تکراری همان سفارش قبلی را برمی‌گرداند.
    // تماس REST قیمت بیرون از تراکنش دیتابیس است؛ تراکنش فقط ذخیره‌ی سفارش و Outbox است.
    public Order placeOrder(Long accountId, Long productId, int quantity, String idempotencyKey) {
        var existing = orders.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();
        var product = downstream.getProduct(productId);
        long total = product.price() * quantity;
        return createOrder(accountId, productId, quantity, total, idempotencyKey);
    }
    public Order createOrder(Long accountId, Long productId, int quantity, long total, String idempotencyKey) {
        // TransactionTemplate چون صدا زدن متد @Transactional از داخل همان کلاس از پروکسی رد نمی‌شود.
        return tx.execute(status -> {
            var existing = orders.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
            Order order = orders.save(new Order(accountId, productId, quantity, total, idempotencyKey));
            outbox.save(new OutboxEvent(UUID.randomUUID().toString(), RabbitConfig.ORDER_CREATED,
                order.getId(), accountId, productId, quantity, total, null));
            return order;
        });
    }
    @Transactional
    public void onPaymentCompleted(BankEvent event) { finish(event, "CONFIRMED", null); }
    @Transactional
    public void onPaymentFailed(BankEvent event) { finish(event, "FAILED", event.reason()); }
    @Transactional
    public void onStockFailed(BankEvent event) { finish(event, "FAILED", event.reason()); }
    private void finish(BankEvent event, String status, String reason) {
        if (processed.existsById(event.eventId())) return;
        processed.save(new ProcessedEvent(event.eventId()));
        orders.findById(event.orderId()).ifPresent(o -> {
            if (!"PENDING".equals(o.getStatus())) return;
            o.setStatus(status); o.setFailureReason(reason);
        });
    }
    public record Dashboard(List<DownstreamClient.AccountView> accounts,
                            List<DownstreamClient.ProductView> products,
                            List<Order> orders, long confirmedOrders, long failedOrders) {}
    // گزارش داشبورد: حساب‌ها و کالاها موازی خوانده می‌شوند (CompletableFuture روی Virtual Threadها).
    public Dashboard dashboard() {
        String token = downstream.currentToken();
        var accountsF = CompletableFuture.supplyAsync(() -> downstream.getAccounts(token));
        var productsF = CompletableFuture.supplyAsync(() -> downstream.getProducts(token));
        List<Order> all = list();
        long confirmed = all.stream().filter(o -> "CONFIRMED".equals(o.getStatus())).count();
        long failed = all.stream().filter(o -> "FAILED".equals(o.getStatus())).count();
        return new Dashboard(accountsF.join(), productsF.join(), all, confirmed, failed);
    }
}
