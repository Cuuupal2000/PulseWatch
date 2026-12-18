package com.pulsewatch.repository;

import com.pulsewatch.domain.Monitor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MonitorRepository extends JpaRepository<Monitor, UUID> {
    List<Monitor> findAllByOrderByCreatedAtAsc();
    List<Monitor> findByActiveTrue();
}
