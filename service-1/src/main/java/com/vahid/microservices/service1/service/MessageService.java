package com.vahid.microservices.service1.service;

import com.vahid.microservices.service1.model.Message;
import com.vahid.microservices.service1.repository.MessageRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

// بیزینس ساده: ساخت پیام + محاسبه تعداد کلمه و کاراکتر
@Service
public class MessageService {

    private final MessageRepository repository;

    public MessageService(MessageRepository repository) {
        this.repository = repository;
    }

    public Message createMessage(String text) {
        int wordCount = countWords(text);
        int charCount = text.length();
        return repository.save(text, wordCount, charCount);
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
