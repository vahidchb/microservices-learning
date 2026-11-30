package com.vahid.microservices.service1.model;

import java.time.LocalDateTime;

// پیام: متن + نتیجه محاسبه ساده (تعداد کلمه و کاراکتر) + وضعیت ساگا
// record یعنی یک کلاس ساده و تغییرناپذیر: فقط داده نگه می‌دارد
// status وضعیت پیام در ساگاست: اول CREATED، بعد PROCESSED یا FAILED می‌شود
// (record تغییرناپذیر است، پس تغییر وضعیت یعنی ساختن یک نمونه تازه — در MessageRepository)
public record Message(
        Long id,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt,
        MessageStatus status
) {
}
