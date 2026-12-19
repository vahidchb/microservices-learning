package com.vahid.microservices.inventory.config;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
// قرارداد RabbitMQ: یک TopicExchange و Routing Keyهای روشن برای هر قدم Saga.
@Configuration
public class RabbitConfig {
    public static final String EXCHANGE = "bank.exchange";
    public static final String ORDER_CREATED = "order.created";
    public static final String STOCK_RESERVED = "stock.reserved";
    public static final String STOCK_FAILED = "stock.reservation.failed";
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";
    @Bean public TopicExchange bankExchange() { return new TopicExchange(EXCHANGE); }
    @Bean public MessageConverter jsonConverter() { return new Jackson2JsonMessageConverter(); }
    @Bean public Queue orderCreatedQueue() { return new Queue("inventory.order-created", true); }
    @Bean public Binding orderCreatedBinding(Queue orderCreatedQueue, TopicExchange bankExchange) {
        return BindingBuilder.bind(orderCreatedQueue).to(bankExchange).with(ORDER_CREATED); }
    @Bean public Queue paymentCompletedQueue() { return new Queue("inventory.payment-completed", true); }
    @Bean public Binding paymentCompletedBinding(Queue paymentCompletedQueue, TopicExchange bankExchange) {
        return BindingBuilder.bind(paymentCompletedQueue).to(bankExchange).with(PAYMENT_COMPLETED); }
    @Bean public Queue paymentFailedQueue() { return new Queue("inventory.payment-failed", true); }
    @Bean public Binding paymentFailedBinding(Queue paymentFailedQueue, TopicExchange bankExchange) {
        return BindingBuilder.bind(paymentFailedQueue).to(bankExchange).with(PAYMENT_FAILED); }

    @Bean public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory cf, MessageConverter converter) {
        var f = new SimpleRabbitListenerContainerFactory();
        f.setConnectionFactory(cf); f.setMessageConverter(converter);
        f.setConcurrentConsumers(3); f.setMaxConcurrentConsumers(5);
        return f;
    }
}
