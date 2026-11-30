package com.vahid.microservices.service2.model;

import java.time.LocalDateTime;

// رویداد «پیام ساخته شد» — همان شکلی که سرویس ۱ می‌فرستد.
// این کلاس در سرویس ۲ دوباره تعریف شده (کپی)، چون سرویس‌ها کد مشترک ندارند؛
// قرارداد بین‌شان فقط شکل JSON است: اسم فیلدها باید دقیقاً یکی باشد.
public record MessageEvent(
        Long messageId,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt
) {
}
