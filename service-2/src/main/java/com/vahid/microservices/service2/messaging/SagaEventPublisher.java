package com.vahid.microservices.service2.messaging;

import com.vahid.microservices.service2.config.RabbitConfig;
import com.vahid.microservices.service2.model.MessageEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

// فرستنده رویدادهای «نتیجه پردازش» — سرویس ۲ بعد از اینکه روی پیام کار کرد،
// به سرویس ۱ خبر می‌دهد: یا «پردازش شد» یا «پردازش نشد».
// این دو رویداد، قدم‌های بعدی ساگا هستند؛ بدون آن‌ها سرویس ۱ هیچ‌وقت
// نمی‌فهمد پیامش به کجا رسید و وضعیتش برای همیشه CREATED می‌ماند.
// شکل هر دو رویداد همان MessageEvent است (قرارداد مشترک با سرویس ۱).
@Component
public class SagaEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public SagaEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    // پردازش موفق شد — سرویس ۱ با شنیدن این، پیام را PROCESSED می‌کند
    public void publishMessageProcessed(MessageEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE_NAME,
                RabbitConfig.PROCESSED_ROUTING_KEY,
                event
        );
    }

    // پردازش شکست خورد — سرویس ۱ با شنیدن این، «جبران» می‌کند: پیام را FAILED می‌کند
    public void publishMessageProcessingFailed(MessageEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE_NAME,
                RabbitConfig.FAILED_ROUTING_KEY,
                event
        );
    }
}
