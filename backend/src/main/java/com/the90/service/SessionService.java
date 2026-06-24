package com.the90.service;

import com.the90.dto.SessionResponse;
import com.the90.dto.StaffTableResponse;
import com.the90.dto.TableDto;
import com.the90.entity.*;
import com.the90.repository.RestaurantTableRepository;
import com.the90.repository.TableSessionRepository;
import com.the90.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionService {

    private final TableSessionRepository tableSessionRepository;
    private final RestaurantTableRepository restaurantTableRepository;
    private final OrderRepository orderRepository;
    private final NotificationService notificationService;

    @Value("${app.session.expire-minutes:30}")
    private int expireMinutes;

    @Transactional
    public SessionResponse initSession(String tableToken) {
        RestaurantTable table = restaurantTableRepository.findByQrToken(tableToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid table QR code"));

        // If the table is not EMPTY (meaning active session already exists)
        // we can either return the active session or error. Let's find if there is an active session
        // so that customer doesn't get kicked out if they scan the QR again during their meal!
        // This is a much better user experience!
        if (table.getStatus() != TableStatus.EMPTY) {
            // Find active session for this table (status ACTIVE and not expired)
            Optional<TableSession> activeSessionOpt = tableSessionRepository.findAll().stream()
                    .filter(s -> s.getTable().getId().equals(table.getId()) 
                            && s.getStatus() == SessionStatus.ACTIVE
                            && s.getExpiresAt().isAfter(Instant.now()))
                    .findFirst();

            if (activeSessionOpt.isPresent()) {
                TableSession existing = activeSessionOpt.get();
                log.info("Returning existing active session for table {}", table.getTableNumber());
                return mapToResponse(existing, table);
            } else {
                throw new com.the90.exception.TableConflictException("Table is occupied with a session that is not active or awaiting payment");
            }
        }

        // Initialize new session
        String sessionToken = UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString(); // 64+ characters
        TableSession session = TableSession.builder()
                .table(table)
                .sessionToken(sessionToken)
                .status(SessionStatus.ACTIVE)
                .expiresAt(Instant.now().plusSeconds(expireMinutes * 60L))
                .guestCount(1)
                .build();

        TableSession savedSession = tableSessionRepository.save(session);

        // Update Table status
        table.setStatus(TableStatus.OCCUPIED);
        restaurantTableRepository.save(table);

        // Notify Staff dashboard
        notifyTableUpdate(table);

        log.info("Initialized new session for table {}", table.getTableNumber());
        return mapToResponse(savedSession, table);
    }

    private Optional<TableSession> findActiveSessionByTable(Integer tableId) {
        // Query database or list
        return tableSessionRepository.findAll().stream()
                .filter(s -> s.getTable().getId().equals(tableId) 
                        && (s.getStatus() == SessionStatus.ACTIVE || s.getStatus() == SessionStatus.WAITING_PAYMENT)
                        && s.getExpiresAt().isAfter(Instant.now()))
                .findFirst();
    }

    @Transactional
    public void closeSession(UUID sessionId) {
        TableSession session = tableSessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        session.setStatus(SessionStatus.CLOSED);
        session.setClosedAt(Instant.now());
        tableSessionRepository.save(session);

        RestaurantTable table = session.getTable();
        table.setStatus(TableStatus.EMPTY);
        restaurantTableRepository.save(table);

        notifyTableUpdate(table);
        log.info("Closed session {} for table {}", sessionId, table.getTableNumber());
    }

    /**
     * Periodically runs every 5 minutes (300000ms) to scan for sessions that have expired.
     */
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void expireSessions() {
        log.info("Running scheduled session expiration check...");
        Instant now = Instant.now();
        
        // Find ACTIVE or WAITING_PAYMENT sessions that expired
        List<TableSession> expiredActive = tableSessionRepository.findByStatusAndExpiresAtBefore(SessionStatus.ACTIVE, now);
        List<TableSession> expiredWaiting = tableSessionRepository.findByStatusAndExpiresAtBefore(SessionStatus.WAITING_PAYMENT, now);
        
        expireSessionList(expiredActive);
        expireSessionList(expiredWaiting);
    }

    private void expireSessionList(List<TableSession> sessions) {
        for (TableSession s : sessions) {
            s.setStatus(SessionStatus.EXPIRED);
            s.setClosedAt(Instant.now());
            tableSessionRepository.save(s);
            
            RestaurantTable table = s.getTable();
            table.setStatus(TableStatus.EMPTY);
            restaurantTableRepository.save(table);
            
            log.info("Session {} for table {} has EXPIRED", s.getId(), table.getTableNumber());
            
            // Notify customer that session expired
            notificationService.notifyCustomerSessionExpired(s.getSessionToken());
            
            // Notify staff table updated
            notifyTableUpdate(table);
        }
    }

    public void notifyTableUpdate(RestaurantTable table) {
        TableDto tableDto = TableDto.builder()
                .id(table.getId())
                .tableNumber(table.getTableNumber())
                .status(table.getStatus())
                .capacity(table.getCapacity())
                .build();
        notificationService.notifyStaffTableUpdate(tableDto);
    }

    private SessionResponse mapToResponse(TableSession session, RestaurantTable table) {
        return SessionResponse.builder()
                .sessionId(session.getId())
                .sessionToken(session.getSessionToken())
                .tableNumber(table.getTableNumber())
                .tableToken(table.getQrToken())
                .redirectUrl("/menu?s=" + session.getSessionToken())
                .status(session.getStatus().name())
                .expiresAt(session.getExpiresAt())
                .build();
    }

    public List<StaffTableResponse> getStaffTables() {
        List<RestaurantTable> tables = restaurantTableRepository.findAll();
        
        return tables.stream()
                .map(table -> {
                    Optional<TableSession> activeSessionOpt = findActiveSessionByTable(table.getId());
                    StaffTableResponse.ActiveSessionInfo sessionInfo = null;
                    
                    if (activeSessionOpt.isPresent()) {
                        TableSession session = activeSessionOpt.get();
                        
                        // Sum up total from PENDING orders
                        List<Order> orders = orderRepository.findBySessionIdOrderByCreatedAtDesc(session.getId());
                        long totalAmount = orders.stream()
                                .filter(o -> o.getStatus() == OrderStatus.PENDING)
                                .mapToLong(Order::getTotalAmount)
                                .sum();
                                
                        sessionInfo = StaffTableResponse.ActiveSessionInfo.builder()
                                .sessionId(session.getId())
                                .sessionToken(session.getSessionToken())
                                .status(session.getStatus().name())
                                .expiresAt(session.getExpiresAt())
                                .totalAmount(totalAmount)
                                .build();
                    }
                    
                    return StaffTableResponse.builder()
                            .id(table.getId())
                            .tableNumber(table.getTableNumber())
                            .status(table.getStatus())
                            .capacity(table.getCapacity())
                            .positionX(table.getPositionX())
                            .positionY(table.getPositionY())
                            .qrToken(table.getQrToken())
                            .activeSession(sessionInfo)
                            .build();
                })
                .sorted(java.util.Comparator.comparing(StaffTableResponse::getTableNumber))
                .toList();
    }
}
