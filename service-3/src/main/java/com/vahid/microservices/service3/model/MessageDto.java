package com.vahid.microservices.service3.model;

import java.time.LocalDateTime;

// شکل پیام، همان‌طور که سرویس ۱ برمی‌گرداند (کپیِ قرارداد، نه کد مشترک)
// فیلدها باید دقیقاً هم‌نام JSON سرویس ۱ باشند، وگرنه Jackson پرشان نمی‌کند
public record MessageDto(
        Long id,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt
) {
}
