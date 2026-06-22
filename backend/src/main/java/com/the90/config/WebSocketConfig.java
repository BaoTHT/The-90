package com.the90.config;

import com.the90.entity.SessionStatus;
import com.the90.entity.TableSession;
import com.the90.repository.TableSessionRepository;
import com.the90.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.security.Principal;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 99)
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtTokenProvider jwtTokenProvider;
    private final TableSessionRepository tableSessionRepository;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Enable a broker for client subscriptions
        registry.enableSimpleBroker("/topic", "/queue");
        
        // Prefix for client to send messages to application destination handlers
        registry.setApplicationDestinationPrefixes("/app");
        
        // Prefix for sending private messages to specific users
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                
                if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
                    // Check Authorization header (JWT)
                    String bearerToken = accessor.getFirstNativeHeader("Authorization");
                    
                    if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
                        String jwt = bearerToken.substring(7);
                        if (jwtTokenProvider.validateToken(jwt)) {
                            Authentication auth = jwtTokenProvider.getAuthentication(jwt);
                            accessor.setUser(auth);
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
                                }
                            }
                        }
                    }
                }
                return message;
            }
        });
    }
}
