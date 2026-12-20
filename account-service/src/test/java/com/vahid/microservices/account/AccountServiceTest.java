package com.vahid.microservices.account;

import com.vahid.microservices.account.model.Account;
import com.vahid.microservices.account.model.LedgerTransaction;
import com.vahid.microservices.account.repository.AccountRepository;
import com.vahid.microservices.account.repository.LedgerTransactionRepository;
import com.vahid.microservices.account.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountServiceTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final LedgerTransactionRepository ledger = mock(LedgerTransactionRepository.class);
    private final AccountService service = new AccountService(accounts, ledger);

    @Test
    void debitWithInsufficientBalanceFails() {
        when(ledger.findByIdempotencyKey("k1")).thenReturn(Optional.empty());
        when(accounts.findByIdForUpdate(1L)).thenReturn(Optional.of(new Account("vahid", "وحید", "IR-1", 100, true)));
        var ex = assertThrows(ResponseStatusException.class,
            () -> service.debit(1L, 200, "k1", "test"));
        assertEquals(422, ex.getStatusCode().value());
        verify(ledger, never()).save(any());
    }

    @Test
    void debitReplayWithSameIdempotencyKeyReturnsSameTransaction() {
        var existing = new LedgerTransaction(1L, "DEBIT", 50, 950, "k2", "test");
        when(ledger.findByIdempotencyKey("k2")).thenReturn(Optional.of(existing));
        var result = service.debit(1L, 50, "k2", "test");
        assertSame(existing, result);
        verify(accounts, never()).findByIdForUpdate(any());
    }

    @Test
    void defaultAccountIsResolvedByUsername() {
        var main = new Account("vahid", "وحید", "IR-1001", 5000000, true);
        when(accounts.findByUsernameAndDefaultAccountTrue("vahid")).thenReturn(Optional.of(main));
        var result = service.defaultAccount("vahid");
        assertSame(main, result);
        assertTrue(result.isDefaultAccount());
    }

    @Test
    void userWithoutDefaultAccountGets404() {
        when(accounts.findByUsernameAndDefaultAccountTrue("nobody")).thenReturn(Optional.empty());
        var ex = assertThrows(ResponseStatusException.class,
            () -> service.defaultAccount("nobody"));
        assertEquals(404, ex.getStatusCode().value());
    }
}
