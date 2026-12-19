package com.vahid.microservices.payment.repository;
import com.vahid.microservices.payment.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {}
