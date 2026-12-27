package com.spendwise.identity.service;

import com.spendwise.identity.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class JwtService {

    private static final long ACCESS_TOKEN_EXPIRY_SECONDS = 900;

    private final JwtEncoder jwtEncoder;

    public String generateAccessToken(User user) {

        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(ACCESS_TOKEN_EXPIRY_SECONDS);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("spendwise")
                .issuedAt(now)
                .expiresAt(expiry)
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    public long getAccessTokenExpirySeconds() {
        return ACCESS_TOKEN_EXPIRY_SECONDS;
    }
}