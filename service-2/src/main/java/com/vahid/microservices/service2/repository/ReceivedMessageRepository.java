package com.vahid.microservices.service2.repository;

import com.vahid.microservices.service2.model.MessageEvent;
import com.vahid.microservices.service2.model.ReceivedMessage;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// ذخیره پیام‌های دریافتی در حافظه + شمارنده‌های آمار
// دوباره ConcurrentHashMap و AtomicLong: لیستنر RabbitMQ روی یک Thread جدا
// اجرا می‌شود و هم‌زمان با درخواست‌های HTTP به همین داده دست می‌زند.
@Repository
public class ReceivedMessageRepository {

    private final Map<Long, ReceivedMessage> store = new ConcurrentHashMap<>();
    private final AtomicLong totalWords = new AtomicLong(0);

    public ReceivedMessage save(MessageEvent event) {
        ReceivedMessage received = new ReceivedMessage(
                event.messageId(),
                event.text(),
                event.wordCount(),
                event.charCount(),
                event.createdAt(),
                LocalDateTime.now()
        );
        store.put(received.messageId(), received);
        totalWords.addAndGet(event.wordCount());
        return received;
    }

    public List<ReceivedMessage> findAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<ReceivedMessage> findById(Long messageId) {
        return Optional.ofNullable(store.get(messageId));
    }

    public long totalReceived() {
        return store.size();
    }

    public long totalWords() {
        return totalWords.get();
    }

    // میانگین کلمه در هر پیام — همان «محاسبه ساده» سرویس ۲
    public double averageWords() {
        long count = store.size();
        if (count == 0) {
            return 0;
        }
        return (double) totalWords.get() / count;
    }
}
