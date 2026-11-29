package com.vahid.microservices.eureka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

// سرور رجیستری: همه سرویس‌ها خودشان را اینجا ثبت می‌کنند
// تا گیت‌وی و سرویس‌ها همدیگر را با اسم پیدا کنند، نه با آدرس IP
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
