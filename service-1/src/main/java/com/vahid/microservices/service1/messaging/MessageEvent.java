package com.vahid.microservices.service1.messaging;

import java.time.LocalDateTime;

// رویداد «پیام ساخته شد» — همین شکل JSON به سرویس ۲ می‌رسد.
// سرویس ۲ همین record را (با همان اسم فیلدها) در خودش دارد؛
// قرارداد بین سرویس‌ها فقط همین شکل JSON است، نه کد مشترک.
public record MessageEvent(
        Long messageId,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt
) {
}
