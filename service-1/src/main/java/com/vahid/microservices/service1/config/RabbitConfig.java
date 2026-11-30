package com.vahid.microservices.service1.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// پیکربندی RabbitMQ در سرویس ۱ — باید دقیقاً با سرویس ۲ یکی باشد:
// همان Exchange، همان Queue، همان Routing Key.
// فرستنده هم توپولوژی را تعریف می‌کند تا صف و Exchange از قبل وجود داشته باشند.
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE_NAME = "messages.exchange";
    public static final String QUEUE_NAME = "messages.created.queue";
    public static final String ROUTING_KEY = "message.created";

    // صف و کلید «پردازش شد» — سرویس ۲ بعد از پردازش موفق می‌فرستد، سرویس ۱ گوش می‌دهد
    public static final String PROCESSED_QUEUE_NAME = "messages.processed.queue";
    public static final String PROCESSED_ROUTING_KEY = "message.processed";
    // صف و کلید «پردازش نشد» — سرویس ۲ وقتی پردازش شکست می‌خورد می‌فرستد؛
    // سرویس ۱ با شنیدنش «جبران» می‌کند: پیام را FAILED می‌کند
    public static final String FAILED_QUEUE_NAME = "messages.processing.failed.queue";
    public static final String FAILED_ROUTING_KEY = "message.processing.failed";

    @Bean
    public Queue messagesCreatedQueue() {
        return new Queue(QUEUE_NAME, true); // durable: با ری‌استارت RabbitMQ پاک نشود
    }

    @Bean
    public TopicExchange messagesExchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Binding messagesCreatedBinding(Queue messagesCreatedQueue, TopicExchange messagesExchange) {
        return BindingBuilder.bind(messagesCreatedQueue).to(messagesExchange).with(ROUTING_KEY);
    }

    // صف «پردازش شد» — جواب موفق سرویس ۲ اینجا می‌آید
    @Bean
    public Queue messagesProcessedQueue() {
        return new Queue(PROCESSED_QUEUE_NAME, true); // durable: با ری‌استارت RabbitMQ پاک نشود
    }

    // صف «پردازش نشد» — جواب ناموفق سرویس ۲ اینجا می‌آید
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

    // تبدیل‌کننده JSON — با ObjectMapper خود اسپرینگ تا LocalDateTime درست سریالایز شود
    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
