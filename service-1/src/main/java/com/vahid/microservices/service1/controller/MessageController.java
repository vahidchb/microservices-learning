package com.vahid.microservices.service1.controller;

import com.vahid.microservices.service1.model.Message;
import com.vahid.microservices.service1.service.MessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// REST API سرویس ۱
// POST /messages     : ساخت پیام جدید
// GET  /messages     : لیست همه پیام‌ها
// GET  /messages/{id}: یک پیام
@RestController
@RequestMapping("/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping
    public Message createMessage(@RequestBody CreateMessageRequest request) {
        return messageService.createMessage(request.text());
    }

    @GetMapping
    public List<Message> getAllMessages() {
        return messageService.getAllMessages();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Message> getMessageById(@PathVariable("id") Long id) {
        return messageService.getMessageById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // ورودی ساخت پیام: فقط متن لازم است
    public record CreateMessageRequest(String text) {
    }
}
