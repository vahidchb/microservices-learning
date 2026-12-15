package com.vahid.microservices.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

// امنیت گیت‌وی — حالا استاندارد (درس ۷)، نه فیلتر دستی درس ۵.
// گیت‌وی یک Resource Server است: توکن Bearer را با کلید عمومی UAA (JWKS)
// چک می‌کند؛ امضا یا انقضا خراب باشد، جواب 401 است و درخواست به سرویس نمی‌رسد.
// آدرس UAA (issuer-uri) در application.yml است و اسپرینگ بقیه را خودش پیدا می‌کند.
// گیت‌وی reactive است (WebFlux/Netty)، برای همین زنجیره‌اش ServerHttpSecurity است،
// نه HttpSecurity سرویس‌های معمولی — ولی قانون‌ها همان‌اند.
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
                .authorizeExchange(exchanges -> exchanges
                        // preflight مرورگر (OPTIONS) توکن ندارد و نباید 401 بگیرد؛
                        // جواب CORS را globalcors در application.yml می‌دهد (درس ۶)
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // هر مسیر دیگری توکن معتبر UAA می‌خواهد
                        .anyExchange().authenticated())
                // چک‌کردن توکن JWT با کلید عمومی UAA — همه‌اش کار خود اسپرینگ است
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(Customizer.withDefaults()))
                // CSRF برای API توکنی لازم نیست: کوکی نشست نداریم که جعل شود،
                // توکن را خود Angular در هدر می‌فرستد
                .csrf(ServerHttpSecurity.CsrfSpec::disable);
        return http.build();
    }
}
