package com.vahid.microservices.order.repository;
import com.vahid.microservices.order.model.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    List<OutboxEvent> findTop50BySentFalseOrderByIdAsc();
}
