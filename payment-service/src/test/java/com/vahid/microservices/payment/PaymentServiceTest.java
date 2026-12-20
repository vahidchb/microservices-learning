package com.vahid.microservices.payment;

import com.vahid.microservices.payment.client.AccountClient;
import com.vahid.microservices.payment.messaging.BankEvent;
import com.vahid.microservices.payment.model.Payment;
import com.vahid.microservices.payment.repository.OutboxEventRepository;
import com.vahid.microservices.payment.repository.PaymentRepository;
import com.vahid.microservices.payment.repository.ProcessedEventRepository;
import com.vahid.microservices.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.util.Optional;

import static org.mockito.Mockito.*;

class PaymentServiceTest {
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final ProcessedEventRepository processed = mock(ProcessedEventRepository.class);
    private final AccountClient accountClient = mock(AccountClient.class);
    private final PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    private final PaymentService service = new PaymentService(
        payments, outbox, processed, accountClient, 900000, txManager);

    private BankEvent event(long amount) {
        return new BankEvent("e1", 1L, "vahid", 2L, 1, amount, null);
    }

    @Test
    void amountAboveGatewayLimitFailsWithoutDebit() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(processed.existsById("e1")).thenReturn(false);
        when(payments.findByOrderId(1L)).thenReturn(Optional.empty(),
            Optional.of(new Payment(1L, "vahid", 1000000, "payment-1")));
        service.onStockReserved(event(1000000));
        verify(accountClient, never()).getDefaultAccountId(any());
        verify(accountClient, never()).debit(any(), anyLong(), any(), any());
        verify(outbox).save(argThat(e -> "payment.failed".equals(e.getRoutingKey())));
    }

    @Test
    void insufficientBalancePublishesPaymentFailed() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(processed.existsById("e1")).thenReturn(false);
        when(payments.findByOrderId(1L)).thenReturn(Optional.empty(),
            Optional.of(new Payment(1L, "vahid", 25000, "payment-1")));
        when(accountClient.getDefaultAccountId("vahid")).thenReturn(1L);
        doThrow(new AccountClient.InsufficientBalance())
            .when(accountClient).debit(any(), anyLong(), any(), any());
        service.onStockReserved(event(25000));
        verify(outbox).save(argThat(e -> "payment.failed".equals(e.getRoutingKey())));
    }

    @Test
    void paymentDebitsDefaultAccountOfOrderOwner() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(processed.existsById("e1")).thenReturn(false);
        var payment = new Payment(1L, "vahid", 25000, "payment-1");
        when(payments.findByOrderId(1L)).thenReturn(Optional.empty(), Optional.of(payment));
        // حساب پیش‌فرض وحید از account-service حل می‌شود؛ در رویداد شماره حساب نیست.
        when(accountClient.getDefaultAccountId("vahid")).thenReturn(1L);
        service.onStockReserved(event(25000));
        verify(accountClient).debit(1L, 25000, "payment-1", "پرداخت سفارش 1");
        org.junit.jupiter.api.Assertions.assertEquals(1L, payment.getAccountId());
        org.junit.jupiter.api.Assertions.assertEquals("COMPLETED", payment.getStatus());
        verify(outbox).save(argThat(e -> "payment.completed".equals(e.getRoutingKey())
            && "vahid".equals(e.getUsername())));
    }

    @Test
    void ownerWithoutDefaultAccountFailsPayment() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(processed.existsById("e1")).thenReturn(false);
        when(payments.findByOrderId(1L)).thenReturn(Optional.empty(),
            Optional.of(new Payment(1L, "vahid", 25000, "payment-1")));
        when(accountClient.getDefaultAccountId("vahid"))
            .thenThrow(new AccountClient.NoDefaultAccount());
        service.onStockReserved(event(25000));
        verify(accountClient, never()).debit(any(), anyLong(), any(), any());
        verify(outbox).save(argThat(e -> "payment.failed".equals(e.getRoutingKey())));
    }
}
