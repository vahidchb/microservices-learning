package com.vahid.microservices.service2.model;

import java.time.LocalDateTime;

// پیامی که سرویس ۲ از صف گرفته و ذخیره کرده است
// receivedAt یعنی «کی به دست سرویس ۲ رسید» — با createdAt سرویس ۱ فرق دارد
public record ReceivedMessage(
        Long messageId,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt,
        LocalDateTime receivedAt
) {
}
