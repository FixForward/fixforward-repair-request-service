
package com.fixforward.repairrequest.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

class JwtConfigTest {

    private static final String TEST_SECRET =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private static final String WRONG_SECRET =
            "YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODkw";

    private static final UUID USER_ID =
            UUID.fromString(
                    "123e4567-e89b-12d3-a456-426614174000"
            );

    private JwtConfig jwtConfig;
    private SecretKey secretKey;
    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {

        jwtConfig = new JwtConfig();

        secretKey = jwtConfig.jwtSecretKey(TEST_SECRET);

        jwtEncoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(secretKey)
        );

        jwtDecoder = jwtConfig.jwtDecoder(secretKey);
    }

    @Test
    void decodesValidIdentityIssuedHs256Token() {

        Instant now = Instant.now();

        String token = generateToken(
                now.minusSeconds(60),
                now.plusSeconds(3600)
        );

        Jwt decoded = jwtDecoder.decode(token);

        assertThat(decoded.getSubject())
                .isEqualTo("customer@example.com");

        assertThat(decoded.getClaimAsString("userId"))
                .isEqualTo(USER_ID.toString());

        assertThat(decoded.getClaimAsStringList("roles"))
                .containsExactly("ROLE_CUSTOMER");

        assertThat(decoded.getExpiresAt())
                .isAfter(Instant.now());
    }

    @Test
    void rejectsTokenWithInvalidSignature() {

        Instant now = Instant.now();

        String token = generateToken(
                now,
                now.plusSeconds(3600)
        );

        String[] parts = token.split("\\.");

        String invalidSignature = Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                        "invalid-signature".getBytes(
                                StandardCharsets.UTF_8
                        )
                );

        String tamperedToken =
                parts[0] + "." + parts[1] + "." + invalidSignature;

        assertThatThrownBy(() ->
                jwtDecoder.decode(tamperedToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {

        Instant now = Instant.now();

        String token = generateToken(
                now,
                now.plusSeconds(3600)
        );

        SecretKey differentKey =
                jwtConfig.jwtSecretKey(WRONG_SECRET);

        JwtDecoder wrongDecoder =
                jwtConfig.jwtDecoder(differentKey);

        assertThatThrownBy(() ->
                wrongDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredToken() {

        Instant now = Instant.now();

        // The token was issued 11 minutes ago and expired 10 minutes ago.
        // Its expiration is still correctly after its issued-at timestamp.
        String expiredToken = generateToken(
                now.minusSeconds(660),
                now.minusSeconds(600)
        );

        assertThatThrownBy(() ->
                jwtDecoder.decode(expiredToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsSecretShorterThanThirtyTwoBytes() {

        String shortSecret = Base64
                .getEncoder()
                .encodeToString(
                        "short-secret".getBytes(
                                StandardCharsets.UTF_8
                        )
                );

        assertThatThrownBy(() ->
                jwtConfig.jwtSecretKey(shortSecret))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "JWT secret must contain at least 32 bytes"
                );
    }

    private String generateToken(
            Instant issuedAt,
            Instant expiresAt) {

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("customer@example.com")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("userId", USER_ID.toString())
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}
