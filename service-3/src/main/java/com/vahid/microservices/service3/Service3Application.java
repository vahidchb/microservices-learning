package com.vahid.microservices.service3;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

// سرویس ۳: گزارش‌ساز — با REST (هم‌زمان) از سرویس ۱ و ۲ می‌خواند و گزارش می‌سازد
// خودش را در Eureka ثبت می‌کند تا گیت‌وی پیدایش کند
// @EnableDiscoveryClient یعنی «می‌توانم از Eureka بپرسم سرویس ۱ و ۲ کجایند»
@SpringBootApplication
@EnableDiscoveryClient
public class Service3Application {
    public static void main(String[] args) {
        SpringApplication.run(Service3Application.class, args);
    }
}
