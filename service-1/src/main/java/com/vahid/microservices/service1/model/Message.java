package com.vahid.microservices.service1.model;

import java.time.LocalDateTime;

// پیام: متن + نتیجه محاسبه ساده (تعداد کلمه و کاراکتر)
// record یعنی یک کلاس ساده و تغییرناپذیر: فقط داده نگه می‌دارد
public record Message(
        Long id,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt
) {
}
