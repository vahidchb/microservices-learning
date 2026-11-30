package com.vahid.microservices.service2;

import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

// سرویس ۲: پیام‌ها را از RabbitMQ می‌گیرد و آمار می‌سازد
// خودش را در Eureka ثبت می‌کند تا گیت‌وی پیدایش کند
// @EnableRabbit یعنی «@RabbitListener ها را فعال کن»
@SpringBootApplication
@EnableDiscoveryClient
@EnableRabbit
public class Service2Application {
    public static void main(String[] args) {
        SpringApplication.run(Service2Application.class, args);
    }
}
