package com.the90.dto;

import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionResponse {
    private UUID sessionId;
    private String sessionToken;
    private String tableNumber;
    private String tableToken;
    private String redirectUrl;
    private String status;
    private Instant expiresAt;
}
