package com.the90.security;

import com.the90.entity.SessionStatus;
import com.the90.entity.TableSession;
import com.the90.repository.TableSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import java.security.Principal;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtUtil jwtUtil;
    private final TableSessionRepository tableSessionRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            // Check Authorization header (JWT)
            String bearerToken = accessor.getFirstNativeHeader("Authorization");
            
            if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
                String jwt = bearerToken.substring(7);
                if (jwtUtil.validateToken(jwt)) {
                    Authentication auth = jwtUtil.getAuthentication(jwt);
                    accessor.setUser(auth);
                    log.info("WebSocket user authenticated: {} with roles {}", auth.getName(), auth.getAuthorities());
                } else {
                    log.warn("Invalid JWT token provided in WebSocket connection request");
                }
            } else {
                // Check X-Session-Token or sessionToken parameter
                String sessionToken = accessor.getFirstNativeHeader("X-Session-Token");
                if (sessionToken == null) {
                    sessionToken = accessor.getFirstNativeHeader("sessionToken");
                }
                
                if (sessionToken != null) {
                    Optional<TableSession> sessionOpt = tableSessionRepository.findBySessionToken(sessionToken);
                    if (sessionOpt.isPresent()) {
                        TableSession session = sessionOpt.get();
                        boolean isValidStatus = session.getStatus() == SessionStatus.ACTIVE 
                                || session.getStatus() == SessionStatus.WAITING_PAYMENT;
                        boolean isNotExpired = session.getExpiresAt().isAfter(Instant.now());
                        
                        if (isValidStatus && isNotExpired) {
                            SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_GUEST");
                            String finalSessionToken = sessionToken;
                            Principal principal = () -> finalSessionToken;
                            
                            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                    principal, finalSessionToken, Collections.singletonList(authority));
                            accessor.setUser(auth);
                            log.info("WebSocket guest authenticated with session token: {}", sessionToken);
                        } else {
                            log.warn("Invalid or expired session status/expiry for WebSocket guest connection request");
                        }
                    } else {
                        log.warn("Session token not found in database for WebSocket guest connection request");
                    }
                }
            }
        }
        return message;
    }
}
