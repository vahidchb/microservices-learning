package com.vahid.microservices.service1.service;

import com.vahid.microservices.service1.messaging.MessageEventPublisher;
import com.vahid.microservices.service1.model.Message;
import com.vahid.microservices.service1.model.MessageStatus;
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

    // سرویس ۲ گفت «پردازش شد» — وضعیت را PROCESSED کن
    public Optional<Message> markProcessed(Long id) {
        return repository.updateStatus(id, MessageStatus.PROCESSED);
    }

    // سرویس ۲ گفت «پردازش نشد» — این «جبران» (compensation) ساگاست:
    // به‌جای پاک کردن پیام (که تاریخچه را از بین می‌برد)، آن را FAILED علامت می‌زنیم
    // تا در گزارش سرویس ۳ معلوم باشد چه اتفاقی افتاده است.
    public Optional<Message> markFailed(Long id) {
        return repository.updateStatus(id, MessageStatus.FAILED);
    }

    // شمردن کلمه: متن را به فاصله‌ها تقسیم می‌کنیم
    private int countWords(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }
}
