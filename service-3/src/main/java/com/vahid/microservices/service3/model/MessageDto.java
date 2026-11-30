package com.vahid.microservices.service3.model;

import java.time.LocalDateTime;

// شکل پیام، همان‌طور که سرویس ۱ برمی‌گرداند (کپیِ قرارداد، نه کد مشترک)
// فیلدها باید دقیقاً هم‌نام JSON سرویس ۱ باشند، وگرنه Jackson پرشان نمی‌کند
// status را String گرفتیم (نه enum) چون سرویس ۳ فقط نام وضعیت را می‌خواهد؛
// Jackson نام enum سرویس ۱ ("CREATED" / "PROCESSED" / "FAILED") را به‌صورت String می‌خواند.
public record MessageDto(
        Long id,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt,
        String status
) {
}
