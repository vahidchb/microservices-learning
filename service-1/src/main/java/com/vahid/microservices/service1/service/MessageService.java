package com.vahid.microservices.service1.service;

import com.vahid.microservices.service1.messaging.MessageEventPublisher;
import com.vahid.microservices.service1.model.Message;
import com.vahid.microservices.service1.repository.MessageRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

// بیزینس ساده: ساخت پیام + محاسبه تعداد کلمه و کاراکتر
// + خبر کردن سرویس ۲ از طریق RabbitMQ (بعد از ذخیره، نه قبلش)
@Service
public class MessageService {

    private final MessageRepository repository;
    private final MessageEventPublisher eventPublisher;

    public MessageService(MessageRepository repository, MessageEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    public Message createMessage(String text) {
        int wordCount = countWords(text);
        int charCount = text.length();
        Message saved = repository.save(text, wordCount, charCount);
        // اول ذخیره، بعد انتشار: اگر انتشار ناموفق بود، پیام در سرویس ۱ هست
        // ولی سرویس ۲ خبر نمی‌شود. ترتیب مهم است: ذخیره = منبع حقیقت.
        eventPublisher.publishMessageCreated(saved);
        return saved;
    }

    public List<Message> getAllMessages() {
        return repository.findAll();
    }

    public Optional<Message> getMessageById(Long id) {
        return repository.findById(id);
    }

    // شمردن کلمه: متن را به فاصله‌ها تقسیم می‌کنیم
    private int countWords(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }
}
