package com.vahid.microservices.account.model;
import jakarta.persistence.*;
// حساب بانکی. balance با تومان به‌صورت عدد صحیح نگه داشته می‌شود تا خطای اعشار پول پیش نیاید.
// @Version برای Optimistic Locking است؛ کم‌کردن پول با قفل ردیف انجام می‌شود (AccountService).
@Entity @Table(name = "accounts")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String ownerName;
    @Column(unique = true, nullable = false) private String accountNumber;
    private long balance;
    @Version private long version;
    protected Account() {}
    public Account(String ownerName, String accountNumber, long balance) {
        this.ownerName = ownerName; this.accountNumber = accountNumber; this.balance = balance;
    }
    public Long getId() { return id; }
    public String getOwnerName() { return ownerName; }
    public String getAccountNumber() { return accountNumber; }
    public long getBalance() { return balance; }
    public void debit(long amount) { balance -= amount; }
    public void credit(long amount) { balance += amount; }
}
