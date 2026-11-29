package com.vahid.microservices.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// گیت‌وی: تنها ورودی سیستم. درخواست‌ها اول به اینجا می‌رسند
// و گیت‌وی آن‌ها را با اسم سرویس (از روی Eureka) به سرویس درست می‌فرستد
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
