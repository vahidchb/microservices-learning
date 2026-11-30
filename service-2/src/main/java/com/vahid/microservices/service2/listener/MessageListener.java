package com.vahid.microservices.service2.listener;

import com.vahid.microservices.service2.config.RabbitConfig;
import com.vahid.microservices.service2.messaging.SagaEventPublisher;
import com.vahid.microservices.service2.model.MessageEvent;
import com.vahid.microservices.service2.repository.ReceivedMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// مصرف‌کننده صف — قلب ارتباط ناهمزمان (async) بین سرویس ۱ و ۲.
// @RabbitListener یعنی: «به این صف گوش بده؛ هر پیامی رسید، این متد را صدا بزن».
// مهم: این متد را سرویس ۱ صدا نمی‌زند و هیچ HTTP‌ای در کار نیست؛
// RabbitMQ پیام را می‌رساند، اسپرینگ آن را از JSON به MessageEvent تبدیل می‌کند
// و این متد روی یک Thread جدا (از استخر لیستنر) اجرا می‌شود.
// قدم دوم ساگا اینجاست: بعد از پردازش، نتیجه را با یک رویداد تازه به سرویس ۱ خبر می‌دهیم.
@Component
public class MessageListener {

    private static final Logger log = LoggerFactory.getLogger(MessageListener.class);

    private final ReceivedMessageRepository repository;
    private final SagaEventPublisher sagaEventPublisher;

    public MessageListener(ReceivedMessageRepository repository, SagaEventPublisher sagaEventPublisher) {
        this.repository = repository;
        this.sagaEventPublisher = sagaEventPublisher;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    public void onMessageCreated(MessageEvent event) {
        // ماشه خطا (فقط برای دموی آموزشی — منطق واقعی نیست):
        // اگر متن پیام کلمه fail داشته باشد، «پردازش» را ناموفق شبیه‌سازی می‌کنیم.
        // در محصول واقعی، اینجا به‌جای این شرط، خطای واقعی پردازش می‌آید
        // (مثلاً خطای اعتبارسنجی یا خطای دیتابیس).
        if (isFailureTrigger(event.text())) {
            log.warn("پیام {} پردازش نشد (متن شامل fail است) — رویداد خطا می‌فرستیم", event.messageId());
            sagaEventPublisher.publishMessageProcessingFailed(event);
            return; // ذخیره نمی‌کنیم: پیام پردازش‌نشده حساب می‌شود و در /stats نمی‌آید
        }
        log.info("پیام {} از صف رسید: {} کلمه", event.messageId(), event.wordCount());
        repository.save(event);
        // قدم بعدی ساگا: به سرویس ۱ خبر بده «پردازش شد»
        sagaEventPublisher.publishMessageProcessed(event);
    }

    // کلمه fail (بزرگ/کوچک فرقی نمی‌کند) یعنی «این پیام را خراب کن» —
    // تا مسیر جبران ساگا را بتوانیم تست کنیم.
    private boolean isFailureTrigger(String text) {
        return text != null && text.toLowerCase().contains("fail");
    }
}
