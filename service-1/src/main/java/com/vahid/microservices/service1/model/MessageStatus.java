package com.vahid.microservices.service1.model;

// وضعیت یک پیام در «ساگا» (تراکنش توزیع‌شده):
// CREATED   = تازه ساخته شده؛ سرویس ۲ هنوز پردازشش نکرده است
// PROCESSED = سرویس ۲ با موفقیت پردازشش کرد (رویداد message.processed رسید)
// FAILED    = سرویس ۲ نتوانست پردازشش کند (رویداد message.processing.failed رسید)
//             یعنی «جبران» (compensation) انجام شد: پیام را پاک نمی‌کنیم، بلکه
//             FAILED علامتش می‌زنیم تا سرنوشتش معلوم باشد و در گزارش دیده شود.
public enum MessageStatus {
    CREATED,
    PROCESSED,
    FAILED
}
