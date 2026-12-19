package com.vahid.microservices.inventory.repository;
import com.vahid.microservices.inventory.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {}
