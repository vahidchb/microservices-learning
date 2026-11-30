package com.vahid.microservices.service2.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// پیکربندی RabbitMQ در سرویس ۲ — باید دقیقاً با سرویس ۱ یکی باشد:
// همان Exchange، همان Queue، همان Routing Key.
// چرا در هر دو سرویس تکرار شده؟ چون سرویس‌ها کد مشترک ندارند؛
// فقط روی «قرارداد» توافق دارند: اسم Exchange و Queue و شکل JSON پیام.
@Configuration
public class RabbitConfig {

    // اسم‌ها را ثابت نگه می‌داریم تا اشتباه تایپی پیش نیاید
    public static final String EXCHANGE_NAME = "messages.exchange";
    public static final String QUEUE_NAME = "messages.created.queue";
    public static final String ROUTING_KEY = "message.created";

    // صف و کلید «پردازش شد» — بعد از پردازش موفق می‌فرستیم، سرویس ۱ گوش می‌دهد
    public static final String PROCESSED_QUEUE_NAME = "messages.processed.queue";
    public static final String PROCESSED_ROUTING_KEY = "message.processed";
    // صف و کلید «پردازش نشد» — وقتی پردازش شکست می‌خورد می‌فرستیم؛
    // سرویس ۱ با شنیدنش «جبران» می‌کند: پیام را FAILED می‌کند
    public static final String FAILED_QUEUE_NAME = "messages.processing.failed.queue";
    public static final String FAILED_ROUTING_KEY = "message.processing.failed";

    // صف: صندوق پستی که پیام‌ها در آن می‌مانند تا سرویس ۲ بخواندشان
    @Bean
    public Queue messagesCreatedQueue() {
        return new Queue(QUEUE_NAME, true); // true یعنی durable: با ری‌استارت RabbitMQ پاک نشود
    }

    // Exchange از نوع Topic: پیام را بر اساس Routing Key به صف (ها) می‌فرستد
    @Bean
    public TopicExchange messagesExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    // Binding: سیم‌کشی — «پیام‌هایی با کلید message.created را ببر به این صف»
    @Bean
    public Binding messagesCreatedBinding(Queue messagesCreatedQueue, TopicExchange messagesExchange) {
        return BindingBuilder.bind(messagesCreatedQueue).to(messagesExchange).with(ROUTING_KEY);
    }

    // صف «پردازش شد» و صف «پردازش نشد» را هم اینجا تعریف می‌کنیم —
    // همان قانون درس ۲: هر دو سرویس توپولوژی را تکرار می‌کنند تا صف‌ها
    // از قبل وجود داشته باشند، هر کدام که اول بالا آمد.
    @Bean
    public Queue messagesProcessedQueue() {
        return new Queue(PROCESSED_QUEUE_NAME, true); // true یعنی durable: با ری‌استارت RabbitMQ پاک نشود
    }

    @Bean
    public Queue messagesProcessingFailedQueue() {
        return new Queue(FAILED_QUEUE_NAME, true);
    }

    @Bean
    public Binding messagesProcessedBinding(Queue messagesProcessedQueue, TopicExchange messagesExchange) {
        return BindingBuilder.bind(messagesProcessedQueue).to(messagesExchange).with(PROCESSED_ROUTING_KEY);
    }

    @Bean
    public Binding messagesProcessingFailedBinding(Queue messagesProcessingFailedQueue, TopicExchange messagesExchange) {
        return BindingBuilder.bind(messagesProcessingFailedQueue).to(messagesExchange).with(FAILED_ROUTING_KEY);
    }

    // تبدیل‌کننده JSON: پیام را به‌صورت JSON می‌فرستد/می‌گیرد، نه بایت خام.
    // ObjectMapper خود اسپرینگ را می‌گیریم تا LocalDateTime درست سریالایز شود.
    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
