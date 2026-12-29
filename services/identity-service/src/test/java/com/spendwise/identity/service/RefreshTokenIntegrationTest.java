package com.spendwise.identity.service;

import com.spendwise.identity.entity.RefreshToken;
import com.spendwise.identity.entity.User;
import com.spendwise.identity.exception.RefreshTokenReuseException;
import com.spendwise.identity.repository.RefreshTokenRepository;
import com.spendwise.identity.repository.UserRepository;
import com.spendwise.identity.dto.response.AuthResponse;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RefreshTokenIntegrationTest {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldPersistFamilyRevocationAfterRefreshTokenReuse() {
        // Arrange: create a real user in PostgreSQL
        User user = new User();
        user.setFullName("Integration Test User");
        user.setEmail("refresh-test-" + UUID.randomUUID() + "@spendwise.test");
        user.setPasswordHash("integration-test-hash");

        user = userRepository.save(user);

        UUID familyId = UUID.randomUUID();

        // Create the original refresh token
        String originalToken =
                refreshTokenService.createRefreshToken(user, familyId);

        // Act: rotate it, making the original token revoked
        var rotatedResponse =
                refreshTokenService.rotateRefreshToken(originalToken);

        String replacementToken = rotatedResponse.refreshToken();

        // Confirm replacement exists and is active
        RefreshToken replacement =
                refreshTokenRepository.findByTokenHash(
                        refreshTokenService.hashToken(replacementToken)
                ).orElseThrow();

        assertNull(replacement.getRevokedAt());

        // Reuse the already-rotated original token
        assertThrows(
                RefreshTokenReuseException.class,
                () -> refreshTokenService.rotateRefreshToken(originalToken)
        );

        // Assert: query PostgreSQL after the service transaction ends
        RefreshToken persistedReplacement =
                refreshTokenRepository.findByTokenHash(
                        refreshTokenService.hashToken(replacementToken)
                ).orElseThrow();

        assertNotNull(
                persistedReplacement.getRevokedAt(),
                "Family revocation should be committed despite the reuse exception"
        );
    }


    @Test
    void shouldRevokeTokenFamilyWhenTwoRequestsRefreshSameTokenConcurrently()
            throws Exception {

        // Arrange: create a real user in PostgreSQL
        User user = new User();
        user.setFullName("Concurrent Refresh Test User");
        user.setEmail(
                "concurrent-refresh-" + UUID.randomUUID()
                        + "@spendwise.test"
        );
        user.setPasswordHash("integration-test-hash");

        user = userRepository.save(user);

        UUID familyId = UUID.randomUUID();

        // Create one original refresh token
        String originalToken =
                refreshTokenService.createRefreshToken(user, familyId);

        // Both requests must start together
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Object> requestA = executor.submit(() -> {

                ready.countDown();
                start.await();

                try {
                    return refreshTokenService.rotateRefreshToken(
                            originalToken
                    );
                } catch (RefreshTokenReuseException exception) {
                    return exception;
                }
            });

            Future<Object> requestB = executor.submit(() -> {

                ready.countDown();
                start.await();

                try {
                    return refreshTokenService.rotateRefreshToken(
                            originalToken
                    );
                } catch (RefreshTokenReuseException exception) {
                    return exception;
                }
            });

            // Wait until both workers are ready
            assertTrue(
                    ready.await(5, TimeUnit.SECONDS),
                    "Both refresh requests should become ready"
            );

            // Release both requests simultaneously
            start.countDown();

            Object resultA = requestA.get(15, TimeUnit.SECONDS);
            Object resultB = requestB.get(15, TimeUnit.SECONDS);

            // Exactly one request should successfully rotate the token
            assertTrue(
                    (resultA instanceof AuthResponse
                            && resultB instanceof RefreshTokenReuseException)
                            ||
                            (resultB instanceof AuthResponse
                                    && resultA instanceof RefreshTokenReuseException),

                    "Unexpected concurrent results. "
                            + "Request A: " + resultA.getClass().getName()
                            + ", Request B: " + resultB.getClass().getName()
            );

            AuthResponse successfulResponse =
                    resultA instanceof AuthResponse response
                            ? response
                            : (AuthResponse) resultB;

            // Find the replacement token created by the successful request
            RefreshToken replacement =
                    refreshTokenRepository.findByTokenHash(
                            refreshTokenService.hashToken(
                                    successfulResponse.refreshToken()
                            )
                    ).orElseThrow();

            // Original token must be revoked and linked to replacement
            RefreshToken original =
                    refreshTokenRepository.findByTokenHash(
                            refreshTokenService.hashToken(originalToken)
                    ).orElseThrow();

            assertNotNull(original.getRevokedAt());
            assertNotNull(original.getReplacedByTokenId());

            assertEquals(
                    replacement.getId(),
                    original.getReplacedByTokenId()
            );

            // Reuse detection should revoke the replacement too
            assertNotNull(
                    replacement.getRevokedAt(),
                    "Replacement token should be revoked after reuse detection"
            );

            // No active refresh tokens should remain in this family
            List<RefreshToken> activeTokens =
                    refreshTokenRepository
                            .findAllByFamilyIdAndRevokedAtIsNull(familyId);

            assertTrue(
                    activeTokens.isEmpty(),
                    "All active tokens in the family should be revoked"
            );

        } finally {
            executor.shutdownNow();
        }
    }

}
