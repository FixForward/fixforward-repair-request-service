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
     * Supports legacy HS256 customer tokens and Identity-issued RS256
     * customer and machine tokens. Unverified JWT metadata selects the
     * audience-specific verifier only; that verifier still validates the
     * signature, issuer, expiry and expected audience.
     */
    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            @Value("${fixforward.oauth2.enabled:false}") boolean oauth2Enabled,
            @Value("${fixforward.oauth2.resource-server.jwk-set-uri:http://localhost:8081/oauth2/jwks}") String jwkSetUri,
            @Value("${fixforward.oauth2.resource-server.customer-issuer:http://localhost:8080}") String customerIssuer,
            @Value("${fixforward.oauth2.resource-server.issuer:http://localhost:8081}") String issuer,
            @Value("${fixforward.oauth2.resource-server.customer-audience:fixforward-api}") String customerAudience,
            @Value("${fixforward.oauth2.resource-server.audience:fixforward-internal-services}") String audience) {

        JwtDecoder customerDecoder = NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        JwtDecoder customerRs256Decoder = null;
        JwtDecoder internalDecoder = null;
        if (oauth2Enabled) {
            NimbusJwtDecoder customerRsaDecoder = NimbusJwtDecoder
                    .withJwkSetUri(jwkSetUri)
                    .jwsAlgorithm(SignatureAlgorithm.RS256)
                    .build();
            OAuth2TokenValidator<Jwt> customerAudienceValidator = jwt ->
                    jwt.getAudience().contains(customerAudience)
                            ? OAuth2TokenValidatorResult.success()
                            : OAuth2TokenValidatorResult.failure(
                                    new OAuth2Error(
                                            OAuth2ErrorCodes.INVALID_TOKEN,
                                            "Customer token audience is not accepted",
                                            null));
            customerRsaDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(customerIssuer),
                    customerAudienceValidator));
            customerRs256Decoder = customerRsaDecoder;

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

        JwtDecoder configuredCustomerRs256Decoder = customerRs256Decoder;
        JwtDecoder configuredInternalDecoder = internalDecoder;

        return token -> {
            final String algorithm;
            final boolean internalServiceToken;
            try {
                SignedJWT parsed = SignedJWT.parse(token);
                algorithm = parsed.getHeader().getAlgorithm().getName();
                var claims = parsed.getJWTClaimsSet().getClaims();
                internalServiceToken = claims.containsKey("client_id")
                        || claims.containsKey("scope")
                        || claims.containsKey("scp");
            } catch (java.text.ParseException exception) {
                throw new JwtException("Invalid JWT compact serialization", exception);
            }

            return switch (algorithm) {
                case "HS256" -> customerDecoder.decode(token);
                case "RS256" -> {
                    if (configuredInternalDecoder == null || configuredCustomerRs256Decoder == null) {
                        throw new JwtException("RS256 tokens are disabled");
                    }
                    // Unverified claims select the issuer/audience-specific validator only.
                    // The selected decoder still verifies the RS256 signature, issuer and audience.
                    yield (internalServiceToken
                            ? configuredInternalDecoder
                            : configuredCustomerRs256Decoder).decode(token);
                }
                default -> throw new JwtException("Unsupported JWT signing algorithm");
            };
        };
    }
}
