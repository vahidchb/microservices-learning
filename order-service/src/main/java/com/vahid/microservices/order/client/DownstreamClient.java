package com.vahid.microservices.order.client;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.List;
// تماس REST هم‌زمان با سرویس‌های دیگر از راه Eureka، با توکن کاربر (token relay).
// Resilience4j: Retry برای خطای گذرا، CircuitBreaker برای قطع تماس با سرویس خوابیده،
// Bulkhead برای اینکه تماس‌های کند همه‌ی Threadها را نگیرند. Timeout روی خود RestClient است.
@Component
public class DownstreamClient {
    private final DiscoveryClient discovery;
    private final RestClient rest;
    public DownstreamClient(DiscoveryClient discovery) {
        this.discovery = discovery;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.rest = RestClient.builder().requestFactory(factory).build();
    }
    public record ProductView(Long id, String name, long price, int availableStock, int reservedStock) {}
    public record AccountView(Long id, String username, String ownerName, String accountNumber,
                              long balance, boolean defaultAccount) {}
    private String baseUrl(String serviceId) {
        var instances = discovery.getInstances(serviceId);
        if (instances == null || instances.isEmpty())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, serviceId + " در Eureka نیست");
        return instances.get(0).getUri().toString();
    }
    private String token() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) return jwt.getToken().getTokenValue();
        return null;
    }
    private <T> T get(String serviceId, String path, Class<T> type) {
        return get(serviceId, path, type, token());
    }
    private <T> T get(String serviceId, String path, Class<T> type, String t) {
        var req = rest.get().uri(baseUrl(serviceId) + path);
        if (t != null) req.header(HttpHeaders.AUTHORIZATION, "Bearer " + t);
        return req.retrieve().body(type);
    }
    // توکن کاربر فعلی؛ قبل از رفتن به Thread موازی گرفته می‌شود،
    // چون SecurityContext به Thread دیگر منتقل نمی‌شود.
    public String currentToken() { return token(); }
    @CircuitBreaker(name = "downstream", fallbackMethod = "productFallback")
    @Retry(name = "downstream")
    @Bulkhead(name = "downstream")
    public ProductView getProduct(Long productId) {
        return get("inventory-service", "/products/" + productId, ProductView.class);
    }
    public ProductView productFallback(Long productId, Throwable ex) {
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
            "سرویس انبار در دسترس نیست؛ سفارش ثبت نشد");
    }
    @CircuitBreaker(name = "downstream", fallbackMethod = "accountsFallback")
    @Retry(name = "downstream")
    @Bulkhead(name = "downstream")
    // فقط حساب‌های کاربر لاگین‌کرده، نه همه‌ی حساب‌ها.
    public List<AccountView> getAccounts(String token, String username) {
        AccountView[] arr = get("account-service", "/accounts/by-username/" + username,
            AccountView[].class, token);
        return arr == null ? List.of() : List.of(arr);
    }
    public List<AccountView> accountsFallback(String token, String username, Throwable ex) { return List.of(); }
    @CircuitBreaker(name = "downstream", fallbackMethod = "productsFallback")
    @Retry(name = "downstream")
    @Bulkhead(name = "downstream")
    public List<ProductView> getProducts(String token) {
        ProductView[] arr = get("inventory-service", "/products", ProductView[].class, token);
        return arr == null ? List.of() : List.of(arr);
    }
    public List<ProductView> productsFallback(String token, Throwable ex) { return List.of(); }
}
