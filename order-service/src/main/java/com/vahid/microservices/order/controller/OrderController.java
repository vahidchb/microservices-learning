package com.vahid.microservices.order.controller;
import com.vahid.microservices.order.model.Order;
import com.vahid.microservices.order.service.OrderService;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
@RestController
public class OrderController {
    private final OrderService service;
    public OrderController(OrderService service) { this.service = service; }
    // بدنه‌ی درخواست فقط کالا و تعداد است؛ صاحب سفارش از JWT خوانده می‌شود
    // و شماره حساب در سفارش نیست (انتخاب حساب کار مرحله‌ی پرداخت است).
    public record PlaceOrderRequest(@NotNull Long productId, @Positive int quantity) {}
    @GetMapping("/orders") public List<Order> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(jwt.getSubject());
    }
    // هدر Idempotency-Key را Angular می‌فرستد؛ نبودنش یعنی هر درخواست یک سفارش تازه است.
    @PostMapping("/orders")
    public Order place(@jakarta.validation.Valid @RequestBody PlaceOrderRequest req,
                       @RequestHeader(value = "Idempotency-Key", required = false) String key,
                       @AuthenticationPrincipal Jwt jwt) {
        String idem = (key == null || key.isBlank()) ? UUID.randomUUID().toString() : key;
        try {
            return service.placeOrder(jwt.getSubject(), req.productId(), req.quantity(), idem);
        } catch (DataIntegrityViolationException dup) {
            // دو درخواست هم‌زمان با یک کلید: یکی ساخته شد، دومی همان را برمی‌گرداند.
            return service.list(jwt.getSubject()).stream().filter(o -> idem.equals(o.getIdempotencyKey()))
                .findFirst().orElseThrow(() -> dup);
        }
    }
    @GetMapping("/report/dashboard")
    public OrderService.Dashboard dashboard(@AuthenticationPrincipal Jwt jwt) {
        return service.dashboard(jwt.getSubject());
    }
}
