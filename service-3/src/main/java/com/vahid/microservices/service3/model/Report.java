package com.vahid.microservices.service3.model;

import java.util.List;

// گزارش نهایی: ترکیب «پیام‌های سرویس ۱» + «آمار سرویس ۲»
// inSync یعنی «تعداد پیام‌های ساخته‌شده با تعداد پیام‌های پردازش‌شده برابر است؟»
// اگر RabbitMQ هنوز پیام را نرسانده باشد، false می‌شود — این همان
// «سازگاری نهایی» (eventual consistency) است: دو سرویس همیشه هم‌زمان نیستند
// failedMessages یعنی «چند پیام را سرویس ۲ نتوانست پردازش کند» (وضعیت FAILED در سرویس ۱).
// اگر failedMessages بیشتر از صفر باشد، inSync برای همیشه false می‌ماند — چون آن پیام
// هیچ‌وقت به آمار سرویس ۲ نمی‌رسد؛ این دیگر «تأخیر سازگاری نهایی» نیست، یک شکست
// واقعی است که گزارش دلیلش را نشان می‌دهد.
public record Report(
        long totalMessages,
        long totalWords,
        double averageWords,
        long processedMessages,
        long failedMessages,
        boolean inSync,
        List<MessageDto> messages
) {
}
