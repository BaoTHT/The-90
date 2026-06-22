package com.the90.security;

import com.the90.entity.SessionStatus;
import com.the90.entity.TableSession;
import com.the90.repository.TableSessionRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class SessionTokenAuthenticationFilter extends OncePerRequestFilter {

    private final TableSessionRepository tableSessionRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        
        try {
            String token = getSessionTokenFromRequest(request);

            if (StringUtils.hasText(token)) {
                Optional<TableSession> sessionOpt = tableSessionRepository.findBySessionToken(token);

                if (sessionOpt.isPresent()) {
                    TableSession session = sessionOpt.get();
                    
                    // Session is valid if ACTIVE or WAITING_PAYMENT and not expired
                    boolean isValidStatus = session.getStatus() == SessionStatus.ACTIVE 
                            || session.getStatus() == SessionStatus.WAITING_PAYMENT;
                    boolean isNotExpired = session.getExpiresAt().isAfter(Instant.now());

                    if (isValidStatus && isNotExpired) {
                        // Set GUEST security context
                        // Username is the session token, authority is ROLE_GUEST
                        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_GUEST");
                        UserDetails principal = new User(session.getSessionToken(), "", Collections.singletonList(authority));
                        
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                principal, token, Collections.singletonList(authority));
                        
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    } else {
                        log.warn("Invalid or expired session token: status={}, expiresAt={}", 
                                session.getStatus(), session.getExpiresAt());
                    }
                }
            }
        } catch (Exception ex) {
            log.error("Could not set guest session authentication", ex);
        }

        filterChain.doFilter(request, response);
    }

    private String getSessionTokenFromRequest(HttpServletRequest request) {
        String token = request.getHeader("X-Session-Token");
        if (!StringUtils.hasText(token)) {
            token = request.getParameter("sessionToken");
        }
        return token;
    }
}
