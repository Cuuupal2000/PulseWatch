package com.pulsewatch.repository;

import com.pulsewatch.domain.HealthCheckResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface HealthCheckRepository extends JpaRepository<HealthCheckResult, UUID> {
    List<HealthCheckResult> findTop30ByMonitorIdOrderByCheckedAtDesc(UUID monitorId);
    void deleteByMonitorId(UUID monitorId);
}
