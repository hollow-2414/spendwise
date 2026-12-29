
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EntityManager entityManager;


    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private User user;
    private RefreshToken currentToken;

    @BeforeEach
    void setUp() {

        refreshTokenService = new RefreshTokenService(
                refreshTokenRepository,
                userRepository,
                jwtService,
                entityManager
        );

        // EntityManager is mocked in unit tests.
        // Make the explicit refresh call a no-op.
        lenient().doNothing().when(entityManager)
                .refresh(any(RefreshToken.class), any(LockModeType.class));

        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("test@example.com");

        currentToken = new RefreshToken();
        currentToken.setId(UUID.randomUUID());
        currentToken.setUser(user);
        currentToken.setTokenHash(
                refreshTokenService.hashToken("old-refresh-token")
        );
        currentToken.setFamilyId(UUID.randomUUID());
        currentToken.setExpiresAt(
                Instant.now().plusSeconds(3600)
        );
    }

    /*
     * Stubs the complete lookup and locking flow for a known token:
     *
     * 1. Initial non-locking lookup.
     * 2. User row lock.
     * 3. Refresh token row lock.
     *
     * Use this helper only when the test does not need to simulate
     * a different findByTokenHash() behavior.
     */
    private void stubKnownToken() {

        when(refreshTokenRepository.findByTokenHash(
                currentToken.getTokenHash()
        )).thenReturn(Optional.of(currentToken));

        when(userRepository.findByIdForUpdate(user.getId()))
                .thenReturn(Optional.of(user));

        when(refreshTokenRepository.findByTokenHashForUpdate(
                currentToken.getTokenHash()
        )).thenReturn(Optional.of(currentToken));
    }

    @Test
    void shouldRotateRefreshTokenSuccessfully() {

        when(jwtService.getAccessTokenExpirySeconds())
                .thenReturn(900L);

        when(jwtService.generateAccessToken(user))
                .thenReturn("new-access-token");

        /*
         * Do not use stubKnownToken() here.
         *
         * Rotation performs findByTokenHash() twice:
         * - First to locate the original token.
         * - Second to retrieve the newly saved replacement.
         *
         * This answer simulates both lookups.
         */
        when(userRepository.findByIdForUpdate(user.getId()))
                .thenReturn(Optional.of(user));

        when(refreshTokenRepository.findByTokenHashForUpdate(
                currentToken.getTokenHash()
        )).thenReturn(Optional.of(currentToken));

        RefreshToken replacementToken = new RefreshToken();
        replacementToken.setId(UUID.randomUUID());
        replacementToken.setUser(user);
        replacementToken.setFamilyId(currentToken.getFamilyId());
        replacementToken.setExpiresAt(
                Instant.now().plusSeconds(3600)
        );

        when(refreshTokenRepository.findByTokenHash(anyString()))
                .thenAnswer(invocation -> {

                    String hash = invocation.getArgument(0);

                    if (hash.equals(currentToken.getTokenHash())) {
                        return Optional.of(currentToken);
                    }

                    replacementToken.setTokenHash(hash);

                    return Optional.of(replacementToken);
                });

        AuthResponse response =
                refreshTokenService.rotateRefreshToken(
                        "old-refresh-token"
                );

        // Response assertions
        assertNotNull(response);
        assertEquals("new-access-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(900L, response.expiresIn());

        assertNotNull(response.refreshToken());
        assertNotEquals("old-refresh-token", response.refreshToken());

        // Original token should be revoked and linked to replacement
        assertNotNull(currentToken.getRevokedAt());
        assertNotNull(currentToken.getReplacedByTokenId());

        assertEquals(
                replacementToken.getId(),
                currentToken.getReplacedByTokenId()
        );

        // Replacement belongs to the same session family
        assertEquals(
                currentToken.getFamilyId(),
                replacementToken.getFamilyId()
        );

        // Replacement hash must match the returned raw token
        assertEquals(
                replacementToken.getTokenHash(),
                refreshTokenService.hashToken(response.refreshToken())
        );

        // Both initial and replacement lookups occurred
        verify(refreshTokenRepository, times(2))
                .findByTokenHash(anyString());

        // Locking sequence
        verify(userRepository)
                .findByIdForUpdate(user.getId());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(
                        currentToken.getTokenHash()
                );

        // Replacement and original token are saved
        verify(refreshTokenRepository, times(2))
                .save(any(RefreshToken.class));

        verify(jwtService).generateAccessToken(user);
        verify(jwtService).getAccessTokenExpirySeconds();

        verify(refreshTokenRepository, never())
                .saveAll(anyList());
    }

    @Test
    void shouldRevokeTokenFamilyWhenRotatedTokenIsReused() {

        // Simulate a token that has already been rotated
        currentToken.setRevokedAt(Instant.now());
        currentToken.setReplacedByTokenId(UUID.randomUUID());

        // Another active token belonging to the same family
        RefreshToken activeToken = new RefreshToken();
        activeToken.setId(UUID.randomUUID());
        activeToken.setUser(user);
        activeToken.setFamilyId(currentToken.getFamilyId());
        activeToken.setTokenHash(
                refreshTokenService.hashToken("active-refresh-token")
        );
        activeToken.setExpiresAt(
                Instant.now().plusSeconds(3600)
        );

        stubKnownToken();

        when(refreshTokenRepository.findAllByFamilyIdAndRevokedAtIsNull(
                currentToken.getFamilyId()
        )).thenReturn(List.of(activeToken));

        RefreshTokenReuseException exception = assertThrows(
                RefreshTokenReuseException.class,
                () -> refreshTokenService.rotateRefreshToken(
                        "old-refresh-token"
                )
        );

        assertEquals(
                "Refresh token reuse detected",
                exception.getMessage()
        );

        // Active token in the same family must be revoked
        assertNotNull(activeToken.getRevokedAt());

        verify(refreshTokenRepository)
                .findByTokenHash(currentToken.getTokenHash());

        verify(userRepository)
                .findByIdForUpdate(user.getId());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(
                        currentToken.getTokenHash()
                );

        verify(refreshTokenRepository)
                .findAllByFamilyIdAndRevokedAtIsNull(
                        currentToken.getFamilyId()
                );

        verify(refreshTokenRepository)
                .saveAll(List.of(activeToken));

        // Reuse detection must not issue new access tokens
        verify(jwtService, never())
                .generateAccessToken(any(User.class));

        // No replacement should be created
        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));
    }

    @Test
    void shouldRejectExpiredRefreshToken() {

        currentToken.setExpiresAt(
                Instant.now().minusSeconds(60)
        );

        stubKnownToken();

        InvalidRefreshTokenException exception = assertThrows(
                InvalidRefreshTokenException.class,
                () -> refreshTokenService.rotateRefreshToken(
                        "old-refresh-token"
                )
        );

        assertEquals(
                "Refresh token has expired",
                exception.getMessage()
        );

        // Initial lookup and locking should have occurred
        verify(refreshTokenRepository)
                .findByTokenHash(currentToken.getTokenHash());

        verify(userRepository)
                .findByIdForUpdate(user.getId());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(
                        currentToken.getTokenHash()
                );

        // Expired token must not be rotated or saved
        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));

        verify(refreshTokenRepository, never())
                .saveAll(anyList());

        verify(jwtService, never())
                .generateAccessToken(any(User.class));
    }

    @Test
    void shouldRejectUnknownRefreshToken() {

        when(refreshTokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.empty());

        InvalidRefreshTokenException exception = assertThrows(
                InvalidRefreshTokenException.class,
                () -> refreshTokenService.rotateRefreshToken(
                        "unknown-refresh-token"
                )
        );

        assertEquals(
                "Invalid refresh token",
                exception.getMessage()
        );

        // No user or token locks for an unknown token
        verify(userRepository, never())
                .findByIdForUpdate(any(UUID.class));

        verify(refreshTokenRepository, never())
                .findByTokenHashForUpdate(anyString());

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));

        verify(jwtService, never())
                .generateAccessToken(any(User.class));
    }

    @Test
    void shouldRevokeActiveRefreshTokenOnLogout() {

        stubKnownToken();

        refreshTokenService.revokeRefreshToken(
                "old-refresh-token"
        );

        assertNotNull(currentToken.getRevokedAt());

        // Verify lookup and locking flow
        verify(refreshTokenRepository)
                .findByTokenHash(currentToken.getTokenHash());

        verify(userRepository)
                .findByIdForUpdate(user.getId());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(
                        currentToken.getTokenHash()
                );

        // Active token should be saved after revocation
        verify(refreshTokenRepository)
                .save(currentToken);

        verify(refreshTokenRepository, never())
                .saveAll(anyList());
    }

    @Test
    void shouldNotFailWhenLoggingOutUnknownToken() {

        when(refreshTokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(
                () -> refreshTokenService.revokeRefreshToken(
                        "unknown-refresh-token"
                )
        );

        // Unknown token returns before locking
        verify(userRepository, never())
                .findByIdForUpdate(any(UUID.class));

        verify(refreshTokenRepository, never())
                .findByTokenHashForUpdate(anyString());

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));

        verify(refreshTokenRepository, never())
                .saveAll(anyList());
    }

    @Test
    void shouldNotSaveTokenAgainWhenAlreadyRevoked() {

        currentToken.setRevokedAt(Instant.now());

        stubKnownToken();

        refreshTokenService.revokeRefreshToken(
                "old-refresh-token"
        );

        // Existing revocation remains unchanged
        assertNotNull(currentToken.getRevokedAt());

        // Initial lookup and both locks still happen
        verify(refreshTokenRepository)
                .findByTokenHash(currentToken.getTokenHash());

        verify(userRepository)
                .findByIdForUpdate(user.getId());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(
                        currentToken.getTokenHash()
                );

        // No duplicate persistence for an already revoked token
        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));

        verify(refreshTokenRepository, never())
                .saveAll(anyList());
    }
}
