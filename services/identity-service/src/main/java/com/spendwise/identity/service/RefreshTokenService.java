
package com.spendwise.identity.service;

import com.spendwise.identity.dto.response.AuthResponse;
import com.spendwise.identity.entity.RefreshToken;
import com.spendwise.identity.entity.User;
import com.spendwise.identity.exception.InvalidRefreshTokenException;
import com.spendwise.identity.exception.RefreshTokenReuseException;
import com.spendwise.identity.repository.RefreshTokenRepository;
import com.spendwise.identity.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final long REFRESH_TOKEN_EXPIRY_SECONDS =
            7 * 24 * 60 * 60;

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final EntityManager entityManager;

    @Transactional
    public String createRefreshToken(User user, UUID familyId) {

        String rawToken = generateSecureToken();

        RefreshToken refreshToken = new RefreshToken();

        refreshToken.setUser(user);
        refreshToken.setTokenHash(hashToken(rawToken));
        refreshToken.setFamilyId(familyId);
        refreshToken.setExpiresAt(
                Instant.now().plusSeconds(
                        REFRESH_TOKEN_EXPIRY_SECONDS
                )
        );

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    private String generateSecureToken() {

        byte[] randomBytes = new byte[32];

        SECURE_RANDOM.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    public String hashToken(String rawToken) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return java.util.HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    exception
            );
        }
    }

    @Transactional(noRollbackFor = RefreshTokenReuseException.class)
    public AuthResponse rotateRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);

        // Initial non-locking lookup to identify the user.
        RefreshToken tokenReference = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException(
                        "Invalid refresh token"
                ));

        UUID userId = tokenReference.getUser().getId();

        // Serialize refresh-token state changes for this user.
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new InvalidRefreshTokenException(
                        "Invalid refresh token"
                ));

        // Re-read and lock the token after acquiring the user lock.
// Re-read and lock the token after acquiring the user lock.
        RefreshToken currentToken = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException(
                        "Invalid refresh token"
                ));

// Force Hibernate to reload the latest database state
// while retaining the pessimistic write lock.
        entityManager.refresh(
                currentToken,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (currentToken.getRevokedAt() != null) {

            if (currentToken.getReplacedByTokenId() != null) {

                revokeTokenFamily(currentToken.getFamilyId());

                throw new RefreshTokenReuseException(
                        "Refresh token reuse detected"
                );
            }

            throw new InvalidRefreshTokenException(
                    "Refresh token has been revoked"
            );
        }

        if (currentToken.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidRefreshTokenException(
                    "Refresh token has expired"
            );
        }

        User user = currentToken.getUser();

        // Create replacement within the same token family.
        String newRefreshToken = createRefreshToken(
                user,
                currentToken.getFamilyId()
        );

        // A normal lookup is sufficient for the newly created token.
        RefreshToken replacement = refreshTokenRepository
                .findByTokenHash(hashToken(newRefreshToken))
                .orElseThrow();

        // Revoke old token and link it to the replacement.
        currentToken.setRevokedAt(Instant.now());
        currentToken.setReplacedByTokenId(replacement.getId());

        refreshTokenRepository.save(currentToken);

        String newAccessToken =
                jwtService.generateAccessToken(user);

        return new AuthResponse(
                newAccessToken,
                newRefreshToken,
                "Bearer",
                jwtService.getAccessTokenExpirySeconds()
        );
    }

    private void revokeTokenFamily(UUID familyId) {

        List<RefreshToken> activeTokens =
                refreshTokenRepository
                        .findAllByFamilyIdAndRevokedAtIsNull(familyId);

        Instant now = Instant.now();

        for (RefreshToken token : activeTokens) {
            token.setRevokedAt(now);
        }

        refreshTokenRepository.saveAll(activeTokens);
    }

    @Transactional
    public void revokeRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);

        // Find user before acquiring locks.
        RefreshToken tokenReference = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElse(null);

        if (tokenReference == null) {
            return;
        }

        UUID userId = tokenReference.getUser().getId();

        // Use the same lock ordering as rotation.
        userRepository.findByIdForUpdate(userId)
                .orElse(null);

        refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .ifPresent(token -> {
                    if (token.getRevokedAt() == null) {
                        token.setRevokedAt(Instant.now());
                        refreshTokenRepository.save(token);
                    }
                });
    }
}
