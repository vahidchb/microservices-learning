package com.vahid.microservices.inventory.messaging;
// قرارداد رویداد Saga بین سرویس‌ها: فقط همین شکل JSON رد و بدل می‌شود، کد مشترک نداریم.
// eventId برای حذف تکراری سمت مصرف‌کننده است (Idempotency مصرف‌کننده).
// شماره حساب در رویداد نیست؛ فقط صاحب سفارش (username) سفر می‌کند و
// payment هنگام پرداخت حساب پیش‌فرض او را از account-service می‌گیرد.
public record BankEvent(String eventId, Long orderId, String username, Long productId,
                        int quantity, long totalAmount, String reason) {}
