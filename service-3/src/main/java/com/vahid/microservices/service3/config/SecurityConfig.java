package com.vahid.microservices.service3.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

// امنیت سرویس 3 — Resource Server استاندارد (درس ۷).
// این سرویس صفحه‌ی لاگین ندارد و نباید هم داشته باشد: لاگین فقط در UAA است (SSO).
// کار این زنجیره فقط این است: توکن Bearer را با کلید عمومی UAA (JWKS) چک کن؛
// نباشد یا خراب باشد، 401 بده — حتی اگر کسی مستقیم به پورت این سرویس بزند
// و گیت‌وی را دور بزند (در درس ۵ این راه باز بود).
// آدرس UAA (issuer-uri) در application.yml است و اسپرینگ بقیه را خودش پیدا می‌کند.
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
                        // همه‌ی endpointها توکن معتبر UAA می‌خواهند
                        .anyRequest().authenticated())
                // چک‌کردن توکن JWT با کلید عمومی UAA — همه‌اش کار خود اسپرینگ است
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(Customizer.withDefaults()))
                // نشست (session) نگه نمی‌داریم: هر درخواست با توکن خودش می‌آید
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF برای API توکنی لازم نیست: کوکی نشست نداریم که جعل شود
                .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
