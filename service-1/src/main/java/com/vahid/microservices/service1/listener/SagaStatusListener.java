package com.vahid.microservices.service1.listener;

import com.vahid.microservices.service1.config.RabbitConfig;
import com.vahid.microservices.service1.messaging.MessageEvent;
import com.vahid.microservices.service1.service.MessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// گیرنده رویدادهای «نتیجه پردازش» — قلب ساگا در سرویس ۱.
// سرویس ۲ بعد از اینکه روی پیام کار کرد، یکی از دو رویداد را می‌فرستد
// و این لیستنر وضعیت پیام را در سرویس ۱ به‌روز می‌کند.
// این همان «جبران» (compensation) است: وقتی مرحله ۲ شکست می‌خورد، مرحله ۱ را
// «برنمی‌گردانیم» (پیام را پاک نمی‌کنیم)؛ بلکه وضعیتش را FAILED می‌کنیم تا
// سرنوشتش معلوم باشد و در گزارش سرویس ۳ دیده شود.
// برای اینکه @RabbitListener کار کند، Service1Application باید @EnableRabbit داشته باشد.
@Component
public class SagaStatusListener {

    private static final Logger log = LoggerFactory.getLogger(SagaStatusListener.class);

    private final MessageService messageService;

    public SagaStatusListener(MessageService messageService) {
        this.messageService = messageService;
    }

    // سرویس ۲ گفت «پردازش شد» → پیام PROCESSED می‌شود
    @RabbitListener(queues = RabbitConfig.PROCESSED_QUEUE_NAME)
    public void onMessageProcessed(MessageEvent event) {
        log.info("پیام {} پردازش شد — وضعیت PROCESSED", event.messageId());
        messageService.markProcessed(event.messageId());
    }

    // سرویس ۲ گفت «پردازش نشد» → جبران: پیام FAILED می‌شود
    @RabbitListener(queues = RabbitConfig.FAILED_QUEUE_NAME)
    public void onMessageProcessingFailed(MessageEvent event) {
        log.warn("پیام {} پردازش نشد — جبران: وضعیت FAILED", event.messageId());
        messageService.markFailed(event.messageId());
    }
}
