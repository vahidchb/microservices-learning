package com.vahid.microservices.payment.service;
import com.vahid.microservices.payment.client.AccountClient;
import com.vahid.microservices.payment.config.RabbitConfig;
import com.vahid.microservices.payment.messaging.BankEvent;
import com.vahid.microservices.payment.model.OutboxEvent;
import com.vahid.microservices.payment.model.Payment;
import com.vahid.microservices.payment.model.ProcessedEvent;
import com.vahid.microservices.payment.repository.OutboxEventRepository;
import com.vahid.microservices.payment.repository.PaymentRepository;
import com.vahid.microservices.payment.repository.ProcessedEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final OutboxEventRepository outbox;
    private final ProcessedEventRepository processed;
    private final AccountClient accountClient;
    private final long gatewayLimit;
    private final org.springframework.transaction.support.TransactionTemplate tx;
    public PaymentService(PaymentRepository payments, OutboxEventRepository outbox,
                          ProcessedEventRepository processed, AccountClient accountClient,
                          @Value("${payment.gateway-limit:900000}") long gatewayLimit,
                          org.springframework.transaction.PlatformTransactionManager txManager) {
        this.payments = payments; this.outbox = outbox; this.processed = processed;
        this.accountClient = accountClient; this.gatewayLimit = gatewayLimit;
        this.tx = new org.springframework.transaction.support.TransactionTemplate(txManager);
    }
    public List<Payment> list() { return payments.findAllByOrderByIdDesc(); }
    // قدم پرداخت Saga: موجودی رزرو شده، حالا پول کم می‌شود.
    // شماره حساب در رویداد نیست؛ payment حساب پیش‌فرض صاحب سفارش (username) را
    // از account-service می‌گیرد و از همان کم می‌کند.
    // درگاه الکی: مبلغ بالاتر از سقف درگاه (پیش‌فرض 900000) رد می‌شود تا مسیر شکست دیده شود.
    // نتیجه با Outbox منتشر می‌شود: payment.completed یا payment.failed.
    // سه فاز: ثبت پرداخت (تراکنش) -> کم‌کردن پول با REST (بیرون تراکنش) ->
    // ثبت نتیجه و Outbox (تراکنش). اگر وسط کار کرش کنیم، Idempotency حساب جلوی کم‌شدن دوباره را می‌گیرد.
    public void onStockReserved(BankEvent event) {
        Boolean alreadyDone = tx.execute(status -> {
            if (processed.existsById(event.eventId())) return true;
            processed.save(new ProcessedEvent(event.eventId()));
            if (payments.findByOrderId(event.orderId()).isPresent()) return true;
            payments.save(new Payment(event.orderId(), event.username(),
                event.totalAmount(), "payment-" + event.orderId()));
            return false;
        });
        if (Boolean.TRUE.equals(alreadyDone)) return;
        String failure = null;
        Long resolvedAccountId = null;
        if (event.totalAmount() > gatewayLimit) {
            failure = "مبلغ از سقف درگاه پرداخت بیشتر است";
        } else {
            try {
                resolvedAccountId = accountClient.getDefaultAccountId(event.username());
                accountClient.debit(resolvedAccountId, event.totalAmount(),
                    "payment-" + event.orderId(), "پرداخت سفارش " + event.orderId());
            } catch (AccountClient.NoDefaultAccount ex) {
                failure = "حساب پیش‌فرض برای صاحب سفارش پیدا نشد";
            } catch (AccountClient.InsufficientBalance ex) {
                failure = "موجودی حساب کافی نیست";
            }
        }
        String result = failure;
        Long accountId = resolvedAccountId;
        tx.executeWithoutResult(status -> {
            boolean ok = result == null;
            payments.findByOrderId(event.orderId()).ifPresent(payment -> {
                payment.setAccountId(accountId);
                payment.setStatus(ok ? "COMPLETED" : "FAILED");
                payment.setFailureReason(result);
            });
            outbox.save(new OutboxEvent(UUID.randomUUID().toString(),
                ok ? RabbitConfig.PAYMENT_COMPLETED : RabbitConfig.PAYMENT_FAILED,
                event.orderId(), event.username(), event.productId(), event.quantity(),
                event.totalAmount(), result));
        });
    }
}
