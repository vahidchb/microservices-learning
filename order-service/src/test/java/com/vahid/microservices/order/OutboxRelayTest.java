package com.vahid.microservices.order;

import com.vahid.microservices.order.messaging.OutboxRelay;
import com.vahid.microservices.order.model.OutboxEvent;
import com.vahid.microservices.order.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class OutboxRelayTest {
    @Test
    void relayPublishesAndMarksSent() {
        var repo = mock(OutboxEventRepository.class);
        var rabbit = mock(RabbitTemplate.class);
        var event = new OutboxEvent("e1", "order.created", 1L, "vahid", 2L, 1, 25000, null);
        when(repo.findTop50BySentFalseOrderByIdAsc()).thenReturn(List.of(event));
        new OutboxRelay(repo, rabbit).relay();
        verify(rabbit).convertAndSend(eq("bank.exchange"), eq("order.created"), any(Object.class));
        assertTrue(event.isSent());
    }
}
