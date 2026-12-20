package com.vahid.microservices.order.repository;
import com.vahid.microservices.order.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    List<Order> findAllByOrderByIdDesc();
    List<Order> findByUsernameOrderByIdDesc(String username);
}
