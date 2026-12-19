package com.vahid.microservices.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.core.publisher.Mono;

// کلید Rate Limit: برای کاربر لاگین‌کرده اسم کاربری داخل توکن، وگرنه IP.
// شمارش درخواست‌ها در Redis نگه داشته می‌شود (RequestRateLimiter در application.yml)
// تا اگر چند نمونه گیت‌وی داشته باشیم، سقف بین همه مشترک باشد.
@Configuration
public class RateLimiterConfig {

    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> exchange.getPrincipal()
                .filter(p -> p instanceof JwtAuthenticationToken)
                .map(p -> ((JwtAuthenticationToken) p).getToken().getSubject())
                .switchIfEmpty(Mono.fromSupplier(() -> {
                    var addr = exchange.getRequest().getRemoteAddress();
                    return addr == null ? "anonymous" : addr.getAddress().getHostAddress();
                }));
    }
}
