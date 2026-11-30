package com.vahid.microservices.service1;

import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

// سرویس ۱: پیام‌ها را ذخیره می‌کند و محاسبه ساده انجام می‌دهد
// خودش را در Eureka ثبت می‌کند تا گیت‌وی پیدایش کند
// @EnableRabbit یعنی «@RabbitListener ها را فعال کن» — برای SagaStatusListener لازم است
// (تا قبل از ساگا، سرویس ۱ فقط فرستنده بود و نیازی به آن نداشت)
@SpringBootApplication
@EnableDiscoveryClient
@EnableRabbit
public class Service1Application {
    public static void main(String[] args) {
        SpringApplication.run(Service1Application.class, args);
    }
}
