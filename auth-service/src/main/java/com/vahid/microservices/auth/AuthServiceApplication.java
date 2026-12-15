package com.vahid.microservices.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

// UAA — مرکز لاگین همه‌ی سیستم (SSO، درس ۷)
// این همان auth-service درس ۵ است که حالا استاندارد شده: به‌جای POST /login ساده،
// یک Authorization Server واقعی OAuth2 + OpenID Connect است (Spring Authorization Server).
// صفحه‌ی لاگین فقط اینجاست؛ هر سه سرویس و گیت‌وی فقط توکن این را قبول می‌کنند.
// کلید خصوصی امضا (RSA) در Vault است و در استارتاپ خوانده می‌شود؛
// کلید عمومی‌اش از راه JWKS منتشر می‌شود تا بقیه امضا را چک کنند.
// خودش را در Eureka هم ثبت می‌کند (با نام uaa) — ولی آدرس issuer آن ثابت است
// (http://localhost:8084) چون مرورگر کاربر باید مستقیم پیدایش کند.
@SpringBootApplication
@EnableDiscoveryClient
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
