package com.vahid.microservices.service2.controller;

import com.vahid.microservices.service2.model.ReceivedMessage;
import com.vahid.microservices.service2.repository.ReceivedMessageRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// REST API سرویس ۲ — برای دیدن چیزی که از صف رسیده است
// GET  /received      : همه پیام‌های دریافتی از RabbitMQ
// GET  /received/{id} : یک پیام دریافتی
// GET  /stats         : آمار — تعداد پیام‌ها، مجموع کلمه‌ها، میانگین کلمه
@RestController
public class ReceivedController {

    private final ReceivedMessageRepository repository;

    public ReceivedController(ReceivedMessageRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/received")
    public List<ReceivedMessage> getAllReceived() {
        return repository.findAll();
    }

    @GetMapping("/received/{id}")
    public ResponseEntity<ReceivedMessage> getReceivedById(@PathVariable("id") Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/stats")
    public StatsResponse getStats() {
        return new StatsResponse(
                repository.totalReceived(),
                repository.totalWords(),
                repository.averageWords()
        );
    }

    public record StatsResponse(long totalMessages, long totalWords, double averageWords) {
    }
}
