package com.vahid.microservices.account.service;
import com.vahid.microservices.account.model.Account;
import com.vahid.microservices.account.model.LedgerTransaction;
import com.vahid.microservices.account.repository.AccountRepository;
import com.vahid.microservices.account.repository.LedgerTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@Service
public class AccountService {
    private final AccountRepository accounts;
    private final LedgerTransactionRepository ledger;
    public AccountService(AccountRepository accounts, LedgerTransactionRepository ledger) {
        this.accounts = accounts; this.ledger = ledger;
    }
    public List<Account> list() { return accounts.findAll(); }
    public List<Account> listByUsername(String username) {
        return accounts.findByUsernameOrderByDefaultAccountDescIdAsc(username);
    }
    // حل حساب پیش‌فرض: انتخاب حساب کار مرحله‌ی پرداخت است، نه سفارش.
    // payment-service با نام کاربری صاحب سفارش این را صدا می‌زند.
    public Account defaultAccount(String username) {
        return accounts.findByUsernameAndDefaultAccountTrue(username).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND,
                "حساب پیش‌فرض برای کاربر پیدا نشد: " + username));
    }
    public Account get(Long id) {
        return accounts.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "حساب پیدا نشد: " + id));
    }
    public List<LedgerTransaction> transactions(Long accountId) {
        return ledger.findByAccountIdOrderByIdDesc(accountId);
    }
    // کم‌کردن پول: اول Idempotency، بعد قفل ردیف، بعد چک موجودی، بعد ثبت دفتر.
    // همه در یک تراکنش دیتابیس؛ یا همه انجام می‌شود یا هیچ‌کدام.
    @Transactional
    public LedgerTransaction debit(Long accountId, long amount, String idempotencyKey, String description) {
        var existing = ledger.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();
        Account account = accounts.findByIdForUpdate(accountId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "حساب پیدا نشد: " + accountId));
        // بعد از گرفتن قفل دوباره چک می‌کنیم: شاید درخواست هم‌زمان قبلی همین کلید را ثبت کرده باشد.
        existing = ledger.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();
        if (amount <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "مبلغ باید مثبت باشد");
        if (account.getBalance() < amount)
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "موجودی کافی نیست");
        account.debit(amount);
        return ledger.save(new LedgerTransaction(accountId, "DEBIT", amount,
            account.getBalance(), idempotencyKey, description));
    }
    @Transactional
    public LedgerTransaction credit(Long accountId, long amount, String idempotencyKey, String description) {
        var existing = ledger.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();
        Account account = accounts.findByIdForUpdate(accountId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "حساب پیدا نشد: " + accountId));
        existing = ledger.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();
        if (amount <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "مبلغ باید مثبت باشد");
        account.credit(amount);
        return ledger.save(new LedgerTransaction(accountId, "CREDIT", amount,
            account.getBalance(), idempotencyKey, description));
    }
}
