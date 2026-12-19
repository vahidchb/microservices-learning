package com.vahid.microservices.account.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
// دفتر تراکنش: هر کم/زیاد شدن پول یک ردیف دارد. idempotencyKey یکتا است تا
// یک پرداخت دوبار از حساب کم نشود، حتی اگر درخواست دوبار برسد.
@Entity @Table(name = "ledger_transactions")
public class LedgerTransaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long accountId;
    private String type; // DEBIT یا CREDIT
    private long amount;
    private long balanceAfter;
    @Column(unique = true, nullable = false) private String idempotencyKey;
    private String description;
    private LocalDateTime createdAt = LocalDateTime.now();
    protected LedgerTransaction() {}
    public LedgerTransaction(Long accountId, String type, long amount, long balanceAfter,
                             String idempotencyKey, String description) {
        this.accountId = accountId; this.type = type; this.amount = amount;
        this.balanceAfter = balanceAfter; this.idempotencyKey = idempotencyKey; this.description = description;
    }
    public Long getId() { return id; }
    public Long getAccountId() { return accountId; }
    public String getType() { return type; }
    public long getAmount() { return amount; }
    public long getBalanceAfter() { return balanceAfter; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
