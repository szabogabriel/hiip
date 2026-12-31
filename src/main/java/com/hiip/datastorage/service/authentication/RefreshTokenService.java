package com.hiip.datastorage.service.authentication;

import com.hiip.datastorage.entity.RefreshToken;
import com.hiip.datastorage.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository repository;
    private final long refreshExpirationMillis;

    public RefreshTokenService(RefreshTokenRepository repository,
                               @Value("${hiip.jwt.refresh-expiration}") long refreshExpirationMillis) {
        this.repository = repository;
        this.refreshExpirationMillis = refreshExpirationMillis;
    }

    @Transactional
    public void register(String token, String username) {
        String hash = hash(token);
        LocalDateTime now = LocalDateTime.now();
        repository.save(new RefreshToken(hash, username, now,
                now.plusSeconds(refreshExpirationMillis / 1000)));
    }

    public boolean isActive(String token, String username) {
        Optional<RefreshToken> stored = repository.findByTokenHashAndRevokedFalse(hash(token));
        return stored.isPresent() && username.equals(stored.get().getUsername())
                && stored.get().getExpiresAt().isAfter(LocalDateTime.now());
    }

    @Transactional
    public boolean rotate(String token, String username) {
        Optional<RefreshToken> stored = repository.findByTokenHashAndRevokedFalse(hash(token));
        if (stored.isEmpty() || !username.equals(stored.get().getUsername())
                || stored.get().getExpiresAt().isBefore(LocalDateTime.now())) {
            return false;
        }
        stored.get().setRevoked(true);
        repository.save(stored.get());
        return true;
    }

    @Transactional
    public void revokeAllForUser(String username) {
        repository.revokeAllByUsername(username);
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void cleanupExpired() {
        repository.deleteExpired(LocalDateTime.now());
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to hash refresh token", e);
        }
    }
}
