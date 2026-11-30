package com.vahid.microservices.service1.messaging;

import com.vahid.microservices.service1.config.RabbitConfig;
import com.vahid.microservices.service1.model.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

// فرستنده رویداد — تنها جایی که سرویس ۱ با RabbitMQ حرف می‌زند.
// RabbitTemplate را اسپرینگ می‌سازد؛ convertAndSend پیام را به JSON تبدیل می‌کند
// و به Exchange می‌دهد؛ Exchange هم بر اساس Routing Key آن را به صف می‌برد.
// نکته مهم: این فرستادن ناهمزمان است (async) — سرویس ۱ منتظر سرویس ۲ نمی‌ماند؛
// به‌محض اینکه پیام به Exchange رسید، متد برمی‌گردد.
@Component
public class MessageEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public MessageEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishMessageCreated(Message message) {
        MessageEvent event = new MessageEvent(
                message.id(),
                message.text(),
                message.wordCount(),
                message.charCount(),
                message.createdAt()
        );
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE_NAME,
                RabbitConfig.ROUTING_KEY,
                event
        );
    }
}
