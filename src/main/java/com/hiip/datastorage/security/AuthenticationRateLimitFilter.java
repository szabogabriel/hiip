package com.hiip.datastorage.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuthenticationRateLimitFilter extends OncePerRequestFilter {
    private final int maxAttempts;
    private final long windowMillis;
    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    public AuthenticationRateLimitFilter(int maxAttempts, long windowMillis) {
        this.maxAttempts = maxAttempts;
        this.windowMillis = windowMillis;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!("POST".equalsIgnoreCase(request.getMethod())
                && (path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/refresh")))) {
            chain.doFilter(request, response);
            return;
        }

        String client = request.getRemoteAddr();
        String key = client + ":" + path;
        Instant cutoff = Instant.now().minusMillis(windowMillis);
        Deque<Instant> timestamps = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= maxAttempts) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Too many authentication requests\"}");
                return;
            }
            timestamps.addLast(Instant.now());
        }
        chain.doFilter(request, response);
    }
}
