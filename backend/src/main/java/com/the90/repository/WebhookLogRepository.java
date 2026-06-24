package com.the90.repository;

import com.the90.entity.WebhookLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WebhookLogRepository extends JpaRepository<WebhookLog, UUID> {
    Optional<WebhookLog> findByEventId(String eventId);

    @org.springframework.data.jpa.repository.Query("SELECT wl FROM WebhookLog wl WHERE :status IS NULL OR wl.status = :status")
    org.springframework.data.domain.Page<WebhookLog> findByStatusOptional(
            @org.springframework.data.repository.query.Param("status") com.the90.entity.WebhookStatus status, 
            org.springframework.data.domain.Pageable pageable);
}
