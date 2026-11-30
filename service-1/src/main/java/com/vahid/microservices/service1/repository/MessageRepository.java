package com.vahid.microservices.service1.repository;

import com.vahid.microservices.service1.model.Message;
import com.vahid.microservices.service1.model.MessageStatus;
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
        // پیام تازه همیشه CREATED است؛ قدم‌های بعدی ساگا وضعیتش را عوض می‌کنند
        Message message = new Message(id, text, wordCount, charCount, LocalDateTime.now(), MessageStatus.CREATED);
        store.put(id, message);
        return message;
    }

    // تغییر وضعیت یک پیام — record تغییرناپذیر است، پس یک نمونه تازه با همان
    // داده‌ها ولی وضعیت جدید می‌سازیم و جای قبلی می‌گذاریم.
    // computeIfPresent اتمیک است: اگر هم‌زمان دو Thread وضعیت را عوض کنند،
    // داده خراب نمی‌شود. اگر پیام نباشد، Optional خالی برمی‌گردد.
    public Optional<Message> updateStatus(Long id, MessageStatus newStatus) {
        return Optional.ofNullable(store.computeIfPresent(id,
                (key, old) -> new Message(
                        old.id(), old.text(), old.wordCount(), old.charCount(), old.createdAt(), newStatus)));
    }

    public List<Message> findAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<Message> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }
}
