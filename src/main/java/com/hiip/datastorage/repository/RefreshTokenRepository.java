package com.hiip.datastorage.repository;

import com.hiip.datastorage.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHashAndRevokedFalse(String tokenHash);

    @Modifying
    @Transactional
    @Query("update RefreshToken r set r.revoked = true where r.username = :username and r.revoked = false")
    int revokeAllByUsername(String username);

    @Modifying
    @Transactional
    @Query("delete from RefreshToken r where r.expiresAt < :now")
    int deleteExpired(LocalDateTime now);
}
