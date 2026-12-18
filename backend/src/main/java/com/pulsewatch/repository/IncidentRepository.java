package com.pulsewatch.repository;

import com.pulsewatch.domain.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
    List<Incident> findTop30ByOrderByStartedAtDesc();
    Optional<Incident> findFirstByMonitorIdAndStatusOrderByStartedAtDesc(UUID monitorId, String status);
    void deleteByMonitorId(UUID monitorId);
}
