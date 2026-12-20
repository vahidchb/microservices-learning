package com.vahid.microservices.account.controller;
import com.vahid.microservices.account.model.Account;
import com.vahid.microservices.account.model.LedgerTransaction;
import com.vahid.microservices.account.service.AccountService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/accounts")
public class AccountController {
    private final AccountService service;
    public AccountController(AccountService service) { this.service = service; }
    @GetMapping public List<Account> list() { return service.list(); }
    // حساب‌های یک کاربر (داشبورد کاربر لاگین‌کرده)؛ پیش‌فرض اول است.
    @GetMapping("/by-username/{username}")
    public List<Account> byUsername(@PathVariable String username) {
        return service.listByUsername(username);
    }
    // حساب پیش‌فرض کاربر؛ payment-service هنگام پرداخت این را می‌گیرد.
    @GetMapping("/by-username/{username}/default")
    public Account defaultAccount(@PathVariable String username) {
        return service.defaultAccount(username);
    }
    @GetMapping("/{id}") public Account get(@PathVariable Long id) { return service.get(id); }
    @GetMapping("/{id}/transactions") public List<LedgerTransaction> transactions(@PathVariable Long id) {
        return service.transactions(id);
    }
    public record MoneyRequest(@Positive long amount, @NotBlank String idempotencyKey, String description) {}
    @PostMapping("/{id}/debit") public LedgerTransaction debit(@PathVariable Long id,
            @jakarta.validation.Valid @RequestBody MoneyRequest req) {
        return service.debit(id, req.amount(), req.idempotencyKey(), req.description());
    }
    @PostMapping("/{id}/credit") public LedgerTransaction credit(@PathVariable Long id,
            @jakarta.validation.Valid @RequestBody MoneyRequest req) {
        return service.credit(id, req.amount(), req.idempotencyKey(), req.description());
    }
}
