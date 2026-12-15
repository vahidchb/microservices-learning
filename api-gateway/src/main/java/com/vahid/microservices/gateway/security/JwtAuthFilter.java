package com.vahid.microservices.gateway.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

// نگهبان گیت‌وی: قبل از اینکه درخواست به سرویس برسد، JWT را چک می‌کند.
// GlobalFilter یعنی روی «همه» مسیرها اجرا می‌شود؛ مسیر لاگین را خودش رد می‌کند.
// ترتیب (getOrder = -1): قبل از مسیریابی اجرا شود تا درخواست بی‌توکن اصلاً به سرویس نرسد.
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final JwtKeyProvider keys;

    public JwtAuthFilter(JwtKeyProvider keys) {
        this.keys = keys;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        // لاگین عمومی است — برای گرفتن توکن نباید توکن داشته باشی!
        // (StripPrefix بعداً /auth را حذف می‌کند، ولی فیلتر مسیر اصلی را می‌بیند)
        if (path.startsWith("/auth/") || path.equals("/auth")) {
            return chain.filter(exchange);
        }

        // درخواست preflight مرورگر (OPTIONS) هدر Authorization ندارد و نباید 401 بگیرد —
        // فیلتر CORS خودش جواب preflight را می‌دهد. بدون این خط، مرورگر هیچ‌وقت
        // نمی‌توانست به گیت‌وی وصل شود (حتی لاگین هم CORS می‌خورد).
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequest().getMethod().name())) {
            return chain.filter(exchange);
        }

        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange, "توکن نیست — اول لاگین کن");
        }

        String token = auth.substring(7);
        try {
            // امضا + انقضا را با همان کلید Vault چک می‌کند.
            // امضای خراب، توکن دست‌کاری‌شده و توکن منقضی، همه JwtException می‌دهند.
            Jwts.parser().verifyWith(keys.secretKey()).build().parseSignedClaims(token);
        } catch (JwtException | IllegalArgumentException e) {
            return unauthorized(exchange, "توکن نامعتبر یا منقضی است");
        }

        // توکن سالم است — درخواست را به سرویس بفرست
        return chain.filter(exchange);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"Unauthorized\",\"message\":\"" + message + "\"}";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
