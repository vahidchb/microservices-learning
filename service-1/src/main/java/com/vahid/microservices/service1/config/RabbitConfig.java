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

    // تبدیل‌کننده JSON — با ObjectMapper خود اسپرینگ تا LocalDateTime درست سریالایز شود
    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
