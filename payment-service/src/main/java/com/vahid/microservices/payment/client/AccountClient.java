package com.vahid.microservices.payment.client;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.Map;
// کم‌کردن پول از حساب با REST هم‌زمان. توکن کاربر اینجا نداریم (رویداد از RabbitMQ آمده)،
// پس payment-service با Client Credentials از UAA توکن داخلی می‌گیرد (کلاینت internal-service)
// و با همان توکن debit را صدا می‌زند. راز کلاینت از متغیر محیطی می‌آید.
@Component
public class AccountClient {
    private final DiscoveryClient discovery;
    private final RestClient rest;
    private final String issuerUri;
    private final String clientSecret;
    private volatile String cachedToken;
    private volatile long tokenExpiresAt;
    public AccountClient(DiscoveryClient discovery,
                         @org.springframework.beans.factory.annotation.Value("${ISSUER_URI:http://localhost:8084}") String issuerUri,
                         @org.springframework.beans.factory.annotation.Value("${INTERNAL_CLIENT_SECRET:internal-secret}") String clientSecret) {
        this.issuerUri = issuerUri;
        this.clientSecret = clientSecret;
        this.discovery = discovery;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.rest = RestClient.builder().requestFactory(factory).build();
    }
    public static class InsufficientBalance extends RuntimeException {}
    public static class NoDefaultAccount extends RuntimeException {}
    public record AccountView(Long id, String username, String ownerName, String accountNumber,
                              long balance, boolean defaultAccount) {}
    // توکن داخلی از UAA؛ تا یک دقیقه مانده به انقضا از کش حافظه خوانده می‌شود.
    private String internalToken() {
        long now = System.currentTimeMillis();
        if (cachedToken != null && now < tokenExpiresAt) return cachedToken;
        synchronized (this) {
            if (cachedToken != null && System.currentTimeMillis() < tokenExpiresAt) return cachedToken;
            String basic = java.util.Base64.getEncoder().encodeToString(
                ("internal-service:" + clientSecret).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var body = rest.post().uri(issuerUri + "/oauth2/token")
                .header("Authorization", "Basic " + basic)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .body("grant_type=client_credentials&scope=internal")
                .retrieve().body(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {});
            cachedToken = String.valueOf(body.get("access_token"));
            long expiresIn = body.get("expires_in") instanceof Number n ? n.longValue() : 600;
            tokenExpiresAt = System.currentTimeMillis() + Math.max(10, expiresIn - 60) * 1000;
            return cachedToken;
        }
    }
    private String accountBaseUrl() {
        var instances = discovery.getInstances("account-service");
        if (instances == null || instances.isEmpty())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "account-service در Eureka نیست");
        return instances.get(0).getUri().toString();
    }
    // حل حساب پیش‌فرض صاحب سفارش از account-service؛ انتخاب حساب کار این مرحله است،
    // نه سفارش. رویداد فقط username را آورده است.
    @CircuitBreaker(name = "downstream")
    @Retry(name = "downstream")
    @Bulkhead(name = "downstream")
    public Long getDefaultAccountId(String username) {
        try {
            AccountView account = rest.get()
                .uri(accountBaseUrl() + "/accounts/by-username/" + username + "/default")
                .header("Authorization", "Bearer " + internalToken())
                .retrieve().body(AccountView.class);
            if (account == null) throw new NoDefaultAccount();
            return account.id();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) throw new NoDefaultAccount();
            throw ex;
        }
    }
    @CircuitBreaker(name = "downstream")
    @Retry(name = "downstream")
    @Bulkhead(name = "downstream")
    public void debit(Long accountId, long amount, String idempotencyKey, String description) {
        String url = accountBaseUrl() + "/accounts/" + accountId + "/debit";
        try {
            rest.post().uri(url)
                .header("Authorization", "Bearer " + internalToken())
                .body(Map.of("amount", amount, "idempotencyKey", idempotencyKey,
                    "description", description == null ? "" : description))
                .retrieve().toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 422) throw new InsufficientBalance();
            throw ex;
        }
    }
}
