package com.vahid.microservices.inventory.service;
import com.vahid.microservices.inventory.messaging.BankEvent;
import com.vahid.microservices.inventory.model.ProcessedEvent;
import com.vahid.microservices.inventory.model.Product;
import com.vahid.microservices.inventory.model.Reservation;
import com.vahid.microservices.inventory.repository.ProcessedEventRepository;
import com.vahid.microservices.inventory.repository.ProductRepository;
import com.vahid.microservices.inventory.repository.ReservationRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@Service
public class InventoryService {
    private final ProductRepository products;
    private final ReservationRepository reservations;
    private final ProcessedEventRepository processed;
    public InventoryService(ProductRepository products, ReservationRepository reservations,
                            ProcessedEventRepository processed) {
        this.products = products; this.reservations = reservations; this.processed = processed;
    }
    // خواندن کالا از Redis کش می‌شود (۶۰ ثانیه). هر تغییر موجودی کش را باطل می‌کند.
    public record ProductView(Long id, String name, long price, int availableStock, int reservedStock)
            implements java.io.Serializable {}
    private ProductView view(Product p) {
        return new ProductView(p.getId(), p.getName(), p.getPrice(), p.getAvailableStock(), p.getReservedStock());
    }
    @Cacheable("products") public List<ProductView> list() {
        return products.findAll().stream().map(this::view).toList();
    }
    @Cacheable(value = "product", key = "#id") public ProductView get(Long id) {
        return view(products.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "کالا پیدا نشد: " + id)));
    }
    // رزرو: قفل ردیف کالا جلوی فروش بیش از موجودی در سفارش‌های هم‌زمان را می‌گیرد.
    // خروجی true یعنی رزرو شد، false یعنی موجودی کافی نیست.
    @Transactional
    @CacheEvict(value = {"products", "product"}, allEntries = true)
    public boolean reserve(BankEvent event) {
        if (processed.existsById(event.eventId())) {
            return reservations.findByOrderId(event.orderId())
                .map(r -> "RESERVED".equals(r.getStatus()) || "CONFIRMED".equals(r.getStatus()))
                .orElse(false);
        }
        processed.save(new ProcessedEvent(event.eventId()));
        if (reservations.findByOrderId(event.orderId()).isPresent()) return true;
        Product product = products.findByIdForUpdate(event.productId()).orElse(null);
        if (product == null || product.getAvailableStock() < event.quantity()) return false;
        product.reserve(event.quantity());
        reservations.save(new Reservation(event.orderId(), event.productId(), event.quantity()));
        return true;
    }
    @Transactional
    @CacheEvict(value = {"products", "product"}, allEntries = true)
    public void confirm(BankEvent event) {
        if (processed.existsById(event.eventId())) return;
        processed.save(new ProcessedEvent(event.eventId()));
        reservations.findByOrderId(event.orderId()).ifPresent(r -> {
            if (!"RESERVED".equals(r.getStatus())) return;
            products.findByIdForUpdate(r.getProductId()).ifPresent(p -> p.confirm(r.getQuantity()));
            r.setStatus("CONFIRMED");
        });
    }
    // جبران Saga: پرداخت شکست خورد، موجودی رزروشده برمی‌گردد.
    @Transactional
    @CacheEvict(value = {"products", "product"}, allEntries = true)
    public void release(BankEvent event) {
        if (processed.existsById(event.eventId())) return;
        processed.save(new ProcessedEvent(event.eventId()));
        reservations.findByOrderId(event.orderId()).ifPresent(r -> {
            if (!"RESERVED".equals(r.getStatus())) return;
            products.findByIdForUpdate(r.getProductId()).ifPresent(p -> p.release(r.getQuantity()));
            r.setStatus("RELEASED");
        });
    }
}
