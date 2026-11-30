package com.vahid.microservices.service3.model;

import java.util.List;

// گزارش نهایی: ترکیب «پیام‌های سرویس ۱» + «آمار سرویس ۲»
// inSync یعنی «تعداد پیام‌های ساخته‌شده با تعداد پیام‌های پردازش‌شده برابر است؟»
// اگر RabbitMQ هنوز پیام را نرسانده باشد، false می‌شود — این همان
// «سازگاری نهایی» (eventual consistency) است: دو سرویس همیشه هم‌زمان نیستند
public record Report(
        long totalMessages,
        long totalWords,
        double averageWords,
        long processedMessages,
        boolean inSync,
        List<MessageDto> messages
) {
}
