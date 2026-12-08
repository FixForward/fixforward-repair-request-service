package com.fixforward.repairrequest.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import javax.crypto.SecretKey;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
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
    private static final String CUSTOMER_ISSUER = "http://identity-customer.test";
    private static final String ISSUER = "http://identity-machine.test";
    private static final String CUSTOMER_AUDIENCE = "fixforward-api";
    private static final String AUDIENCE = "fixforward-internal-services";
    private static final UUID USER_ID =
            UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    private JwtConfig jwtConfig;
    private SecretKey secretKey;
    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;
    private RSAKey rsaKey;
    private HttpServer jwksServer;
    private String jwksUri;

    @BeforeEach
    void setUp() throws Exception {
        jwtConfig = new JwtConfig();
        secretKey = jwtConfig.jwtSecretKey(TEST_SECRET);
        jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        rsaKey = new RSAKeyGenerator(2048).keyID("fixforward-test-key").generate();

        jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jwksServer.createContext("/oauth2/jwks", exchange -> {
            byte[] body = new JWKSet(rsaKey.toPublicJWK())
                    .toString()
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        jwksServer.start();
        jwksUri = "http://127.0.0.1:" + jwksServer.getAddress().getPort()
                + "/oauth2/jwks";

        jwtDecoder = configuredDecoder(true);
    }

    @AfterEach
    void tearDown() {
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @Test
    void decodesValidIdentityIssuedHs256CustomerToken() {
        Instant now = Instant.now();
        String token = generateHs256Token(now.minusSeconds(60), now.plusSeconds(3600));

        Jwt decoded = jwtDecoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo("customer@example.com");
        assertThat(decoded.getClaimAsString("userId")).isEqualTo(USER_ID.toString());
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("ROLE_CUSTOMER");
        assertThat(decoded.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    void decodesValidIdentityIssuedRs256CustomerToken() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256CustomerToken(
                rsaKey, CUSTOMER_ISSUER, CUSTOMER_AUDIENCE, now.minusSeconds(30), now.plusSeconds(300));

        Jwt decoded = jwtDecoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo("customer@example.com");
        assertThat(decoded.getIssuer().toString()).isEqualTo(CUSTOMER_ISSUER);
        assertThat(decoded.getAudience()).containsExactly(CUSTOMER_AUDIENCE);
        assertThat(decoded.getClaimAsString("userId")).isEqualTo(USER_ID.toString());
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void rejectsRs256CustomerTokenWithMachineAudience() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256CustomerToken(
                rsaKey, CUSTOMER_ISSUER, AUDIENCE, now.minusSeconds(10), now.plusSeconds(300));

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsRs256CustomerTokenWithWrongIssuer() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256CustomerToken(
                rsaKey, "http://untrusted-customer-issuer", CUSTOMER_AUDIENCE,
                now.minusSeconds(10), now.plusSeconds(300));

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void decodesValidIdentityIssuedRs256InternalToken() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256Token(
                rsaKey, ISSUER, AUDIENCE, now.minusSeconds(30), now.plusSeconds(300));

        Jwt decoded = jwtDecoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo("matching-service");
        assertThat(decoded.getIssuer().toString()).isEqualTo(ISSUER);
        assertThat(decoded.getAudience()).containsExactly(AUDIENCE);
        assertThat(decoded.getClaimAsString("scope")).isEqualTo("matching.read");
    }

    @Test
    void rejectsRs256TokenWithInvalidSignature() throws Exception {
        RSAKey otherKey = new RSAKeyGenerator(2048).keyID("attacker-key").generate();
        Instant now = Instant.now();
        String token = generateRs256Token(
                otherKey, ISSUER, AUDIENCE, now.minusSeconds(10), now.plusSeconds(300));

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsRs256TokenWithWrongIssuer() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256Token(
                rsaKey, "http://untrusted-issuer", AUDIENCE,
                now.minusSeconds(10), now.plusSeconds(300));

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsRs256TokenWithWrongAudience() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256Token(
                rsaKey, ISSUER, "another-service",
                now.minusSeconds(10), now.plusSeconds(300));

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredRs256Token() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256Token(
                rsaKey, ISSUER, AUDIENCE,
                now.minusSeconds(660), now.minusSeconds(600));

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsHs256TokenSignedWithDifferentSecret() {
        Instant now = Instant.now();
        String token = generateHs256Token(now, now.plusSeconds(3600));
        SecretKey differentKey = jwtConfig.jwtSecretKey(WRONG_SECRET);
        JwtDecoder wrongDecoder = jwtConfig.jwtDecoder(
                differentKey, true, jwksUri, CUSTOMER_ISSUER, ISSUER, CUSTOMER_AUDIENCE, AUDIENCE);

        assertThatThrownBy(() -> wrongDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsRs256WhenInternalOAuth2IsDisabled() throws Exception {
        Instant now = Instant.now();
        String token = generateRs256Token(
                rsaKey, ISSUER, AUDIENCE, now.minusSeconds(10), now.plusSeconds(300));
        JwtDecoder hsOnlyDecoder = jwtConfig.jwtDecoder(
                secretKey, false, jwksUri, CUSTOMER_ISSUER, ISSUER, CUSTOMER_AUDIENCE, AUDIENCE);

        assertThatThrownBy(() -> hsOnlyDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsSecretShorterThanThirtyTwoBytes() {
        String shortSecret = Base64.getEncoder().encodeToString(
                "short-secret".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> jwtConfig.jwtSecretKey(shortSecret))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("JWT secret must contain at least 32 bytes");
    }

    private JwtDecoder configuredDecoder(boolean oauth2Enabled) {
        return jwtConfig.jwtDecoder(
                secretKey, oauth2Enabled, jwksUri, CUSTOMER_ISSUER, ISSUER, CUSTOMER_AUDIENCE, AUDIENCE);
    }

    private String generateHs256Token(Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("customer@example.com")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("userId", USER_ID.toString())
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();
    }

    private String generateRs256CustomerToken(
            RSAKey signingKey,
            String issuer,
            String audience,
            Instant issuedAt,
            Instant expiresAt) throws JOSEException {

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("customer@example.com")
                .issuer(issuer)
                .audience(audience)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .claim("userId", USER_ID.toString())
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .build();

        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(signingKey.getKeyID())
                        .build(),
                claims);
        signedJwt.sign(new RSASSASigner(signingKey.toPrivateKey()));
        return signedJwt.serialize();
    }

    private String generateRs256Token(
            RSAKey signingKey,
            String issuer,
            String audience,
            Instant issuedAt,
            Instant expiresAt) throws JOSEException {

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("matching-service")
                .issuer(issuer)
                .audience(audience)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .claim("scope", "matching.read")
                .build();

        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(signingKey.getKeyID())
                        .build(),
                claims);
        signedJwt.sign(new RSASSASigner(signingKey.toPrivateKey()));
        return signedJwt.serialize();
    }
}
