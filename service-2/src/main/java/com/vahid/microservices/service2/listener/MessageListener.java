package com.vahid.microservices.service2.listener;

import com.vahid.microservices.service2.config.RabbitConfig;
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
@Component
public class MessageListener {

    private static final Logger log = LoggerFactory.getLogger(MessageListener.class);

    private final ReceivedMessageRepository repository;

    public MessageListener(ReceivedMessageRepository repository) {
        this.repository = repository;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    public void onMessageCreated(MessageEvent event) {
        log.info("پیام {} از صف رسید: {} کلمه", event.messageId(), event.wordCount());
        repository.save(event);
    }
}
