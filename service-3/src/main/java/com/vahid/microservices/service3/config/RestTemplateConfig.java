package com.vahid.microservices.service3.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestTemplate;

import java.util.List;

// RestTemplate یعنی «کلاینت HTTP ساده»: با آن به سرویس‌های دیگر GET می‌زنیم
// (در درس‌های بعد، همین کار را با WebClient و Feign هم می‌شود کرد)
@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate() {
        RestTemplate restTemplate = new RestTemplate();

        // Token Relay (درس ۷): از وقتی سرویس ۱ و ۲ هم Resource Server شده‌اند،
        // تماس بدون توکن به آن‌ها 401 می‌گیرد — حتی از طرف سرویس ۳.
        // پس توکن همان کاربری را که گزارش را خواسته، جلو می‌فرستیم:
        // کاربر با توکنش به سرویس ۳ آمده، سرویس ۳ با همان توکن به ۱ و ۲ می‌رود.
        // این اینترسپتور روی همه‌ی درخواست‌های خروجی این RestTemplate اجرا می‌شود
        // تا لازم نباشد در هر متد ServiceClient دستی هدر بگذاریم.
        restTemplate.setInterceptors(List.of((request, body, execution) -> {
            Authentication authentication =
                    SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwtAuth) {
                Jwt jwt = jwtAuth.getToken();
                request.getHeaders().set(HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwt.getTokenValue());
            }
            return execution.execute(request, body);
        }));

        return restTemplate;
    }
}
