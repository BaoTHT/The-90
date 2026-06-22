package com.the90.repository;

import com.the90.entity.SessionStatus;
import com.the90.entity.TableSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TableSessionRepository extends JpaRepository<TableSession, UUID> {
    Optional<TableSession> findBySessionToken(String sessionToken);
    
    List<TableSession> findByStatusAndExpiresAtBefore(SessionStatus status, Instant time);
}
