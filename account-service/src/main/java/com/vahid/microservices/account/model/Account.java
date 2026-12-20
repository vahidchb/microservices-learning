package com.vahid.microservices.account.model;
import jakarta.persistence.*;
// حساب بانکی. هر حساب صاحب دارد (username همان نام کاربری UAA است) و هر کاربر
// دقیقاً یک حساب پیش‌فرض دارد؛ پرداخت از همان حساب پیش‌فرض کم می‌شود.
// balance با تومان به‌صورت عدد صحیح نگه داشته می‌شود تا خطای اعشار پول پیش نیاید.
// @Version برای Optimistic Locking است؛ کم‌کردن پول با قفل ردیف انجام می‌شود (AccountService).
@Entity @Table(name = "accounts")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String username;
    private String ownerName;
    private boolean defaultAccount;
    @Column(unique = true, nullable = false) private String accountNumber;
    private long balance;
    @Version private long version;
    protected Account() {}
    public Account(String username, String ownerName, String accountNumber, long balance,
                   boolean defaultAccount) {
        this.username = username; this.ownerName = ownerName;
        this.accountNumber = accountNumber; this.balance = balance;
        this.defaultAccount = defaultAccount;
    }
    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getOwnerName() { return ownerName; }
    public boolean isDefaultAccount() { return defaultAccount; }
    public String getAccountNumber() { return accountNumber; }
    public long getBalance() { return balance; }
    public void debit(long amount) { balance -= amount; }
    public void credit(long amount) { balance += amount; }
}
