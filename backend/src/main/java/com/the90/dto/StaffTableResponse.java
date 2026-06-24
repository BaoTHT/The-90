package com.the90.dto;

import com.the90.entity.TableStatus;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffTableResponse {
    private Integer id;
    private String tableNumber;
    private TableStatus status;
    private Integer capacity;
    private Integer positionX;
    private Integer positionY;
    private String qrToken;
    private ActiveSessionInfo activeSession;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActiveSessionInfo {
        private UUID sessionId;
        private String sessionToken;
        private String status;
        private Instant expiresAt;
        private Long totalAmount;
    }
}
