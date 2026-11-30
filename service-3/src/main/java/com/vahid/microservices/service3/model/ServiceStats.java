package com.vahid.microservices.service3.model;

// شکل آمار، همان‌طور که سرویس ۲ از GET /stats برمی‌گرداند
public record ServiceStats(
        long totalMessages,
        long totalWords,
        double averageWords
) {
}
