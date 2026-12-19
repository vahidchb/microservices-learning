package com.vahid.microservices.payment.repository;
import com.vahid.microservices.payment.model.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    List<OutboxEvent> findTop50BySentFalseOrderByIdAsc();
}
