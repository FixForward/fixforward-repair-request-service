package com.fixforward.repairrequest.config;

import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
public class JwtConfig {

    @Bean
    public SecretKey jwtSecretKey(
            @Value("${fixforward.jwt.secret}") String secret) {

        byte[] decodedKey = Base64.getDecoder().decode(secret);

        if (decodedKey.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must contain at least 32 bytes");
        }

        return new SecretKeySpec(decodedKey, "HmacSHA256");
    }

    /**
     * Keeps customer HS256 tokens separate from Identity-issued RS256
     * machine tokens. The unverified alg header is used only to select
     * the verifier; the selected decoder still verifies the signature.
     */
    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            @Value("${fixforward.oauth2.enabled:false}") boolean oauth2Enabled,
            @Value("${fixforward.oauth2.resource-server.jwk-set-uri:http://localhost:8081/oauth2/jwks}") String jwkSetUri,
            @Value("${fixforward.oauth2.resource-server.issuer:http://localhost:8081}") String issuer,
            @Value("${fixforward.oauth2.resource-server.audience:fixforward-internal-services}") String audience) {

        JwtDecoder customerDecoder = NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        JwtDecoder internalDecoder = null;
        if (oauth2Enabled) {
            NimbusJwtDecoder rsaDecoder = NimbusJwtDecoder
                    .withJwkSetUri(jwkSetUri)
                    .jwsAlgorithm(SignatureAlgorithm.RS256)
                    .build();

            OAuth2TokenValidator<Jwt> audienceValidator = jwt ->
                    jwt.getAudience().contains(audience)
                            ? OAuth2TokenValidatorResult.success()
                            : OAuth2TokenValidatorResult.failure(
                                    new OAuth2Error(
                                            OAuth2ErrorCodes.INVALID_TOKEN,
                                            "Token audience is not accepted",
                                            null));

            rsaDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(issuer),
                    audienceValidator));

            internalDecoder = rsaDecoder;
        }

        JwtDecoder configuredInternalDecoder = internalDecoder;

        return token -> {
            final String algorithm;
            try {
                algorithm = SignedJWT.parse(token)
                        .getHeader()
                        .getAlgorithm()
                        .getName();
            } catch (java.text.ParseException exception) {
                throw new JwtException("Invalid JWT compact serialization", exception);
            }

            return switch (algorithm) {
                case "HS256" -> customerDecoder.decode(token);
                case "RS256" -> {
                    if (configuredInternalDecoder == null) {
                        throw new JwtException("RS256 service tokens are disabled");
                    }
                    yield configuredInternalDecoder.decode(token);
                }
                default -> throw new JwtException("Unsupported JWT signing algorithm");
            };
        };
    }
}
