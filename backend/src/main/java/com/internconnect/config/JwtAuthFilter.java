package com.internconnect.config;

import com.internconnect.auth.SessionRepository;
import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepo;
    private final SessionRepository sessionRepo;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepo, SessionRepository sessionRepo) {
        this.jwtService = jwtService;
        this.userRepo = userRepo;
        this.sessionRepo = sessionRepo;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                Claims claims = jwtService.parse(token);
                Long userId = Long.parseLong(claims.getSubject());
                Long sid = claims.get("sid", Long.class);
                boolean sessionActive = sid != null && sessionRepo.findById(sid)
                        .map(s -> !s.isRevoked() && s.getUserId().equals(userId))
                        .orElse(false);
                if (sessionActive) {
                    User user = userRepo.findById(userId).orElse(null);
                    if (user != null && !user.isSuspended()) {
                        AuthPrincipal principal = new AuthPrincipal(user.getId(), user.getEmail(), user.getRole(), sid);
                        var auth = new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
                        );
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(req, res);
    }

    public record AuthPrincipal(Long userId, String email, User.Role role, Long sessionId) {}
}
