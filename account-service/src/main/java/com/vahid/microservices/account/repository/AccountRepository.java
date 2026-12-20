package com.vahid.microservices.account.repository;
import com.vahid.microservices.account.model.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface AccountRepository extends JpaRepository<Account, Long> {
    // قفل ردیف حساب: دو پرداخت هم‌زمان روی یک حساب پشت سر هم اجرا می‌شوند، نه هم‌زمان.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long id);
    // حساب‌های یک کاربر؛ پیش‌فرض اول می‌آید.
    List<Account> findByUsernameOrderByDefaultAccountDescIdAsc(String username);
    // حساب پیش‌فرض کاربر؛ payment هنگام پرداخت همین را می‌گیرد.
    Optional<Account> findByUsernameAndDefaultAccountTrue(String username);
}
