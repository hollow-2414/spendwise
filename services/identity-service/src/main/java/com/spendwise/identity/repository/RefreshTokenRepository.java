package com.spendwise.identity.repository;

import com.spendwise.identity.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, UUID> {

    // Normal lookup: used for verification and read-only access
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // Locking lookup: used for concurrent refresh-token rotation
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM RefreshToken token
            WHERE token.tokenHash = :tokenHash
            """)
    Optional<RefreshToken> findByTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    // Find active refresh tokens belonging to one token family
    List<RefreshToken> findAllByFamilyIdAndRevokedAtIsNull(
            UUID familyId
    );
}