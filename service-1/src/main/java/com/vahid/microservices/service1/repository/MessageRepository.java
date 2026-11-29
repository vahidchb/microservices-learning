package com.vahid.microservices.service1.repository;

import com.vahid.microservices.service1.model.Message;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// ذخیره پیام‌ها در حافظه (بدون دیتابیس، برای یادگیری)
// ConcurrentHashMap و AtomicLong امن برای چند Thread هستند
// یعنی اگر همزمان چند درخواست بیاید، داده خراب نمی‌شود
@Repository
public class MessageRepository {

    private final Map<Long, Message> store = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public Message save(String text, int wordCount, int charCount) {
        long id = idGenerator.getAndIncrement();
        Message message = new Message(id, text, wordCount, charCount, LocalDateTime.now());
        store.put(id, message);
        return message;
    }

    public List<Message> findAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<Message> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }
}
