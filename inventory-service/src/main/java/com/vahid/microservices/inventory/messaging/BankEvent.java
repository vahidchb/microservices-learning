package com.vahid.microservices.inventory.messaging;
// قرارداد رویداد Saga بین سرویس‌ها: فقط همین شکل JSON رد و بدل می‌شود، کد مشترک نداریم.
// eventId برای حذف تکراری سمت مصرف‌کننده است (Idempotency مصرف‌کننده).
public record BankEvent(String eventId, Long orderId, Long accountId, Long productId,
                        int quantity, long totalAmount, String reason) {}
