package com.vahid.microservices.inventory;

import com.vahid.microservices.inventory.messaging.BankEvent;
import com.vahid.microservices.inventory.model.Product;
import com.vahid.microservices.inventory.repository.ProductRepository;
import com.vahid.microservices.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

// تست هم‌زمانی: ۱۰ سفارش هم‌زمان برای کالایی با موجودی ۵؛ دقیقاً ۵ تا باید رزرو شوند.
// قفل ردیف کالا جلوی فروش بیش از موجودی را می‌گیرد.
@DataJpaTest
// تراکنش پیش‌فرض تست خاموش است تا Threadهای دیگر کالای ذخیره‌شده را ببینند.
@org.springframework.transaction.annotation.Transactional(
    propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
@Import(InventoryService.class)
@TestPropertySource(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.datasource.url=jdbc:h2:mem:inventory;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver"
})
class InventoryConcurrencyTest {
    @Autowired ProductRepository products;
    @Autowired InventoryService service;
    @Autowired PlatformTransactionManager txManager;

    @Test
    void concurrentReservationsDoNotOversell() throws Exception {
        Long productId = new TransactionTemplate(txManager).execute(status ->
            products.save(new Product("مانیتور", 300000, 5)).getId());
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger reserved = new AtomicInteger();
        var futures = new java.util.ArrayList<Future<?>>();
        for (int i = 0; i < threads; i++) {
            long orderId = i + 1L;
            futures.add(pool.submit(() -> {
                start.await();
                boolean ok = service.reserve(new BankEvent(UUID.randomUUID().toString(),
                    orderId, "vahid", productId, 1, 300000, null));
                if (ok) reserved.incrementAndGet();
                return null;
            }));
        }
        start.countDown();
        for (var f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdown();
        assertEquals(5, reserved.get());
        Product after = products.findById(productId).orElseThrow();
        assertEquals(0, after.getAvailableStock());
        assertEquals(5, after.getReservedStock());
    }
}
