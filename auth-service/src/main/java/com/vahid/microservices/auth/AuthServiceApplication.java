package com.vahid.microservices.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

// سرویس احراز هویت: لاگین می‌گیرد و JWT صادر می‌کند
// کلید امضا در Vault است و در استارتاپ خوانده می‌شود (در هیچ فایل کد/yml نیست)
// خودش را در Eureka ثبت می‌کند تا گیت‌وی پیدایش کند
@SpringBootApplication
@EnableDiscoveryClient
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
