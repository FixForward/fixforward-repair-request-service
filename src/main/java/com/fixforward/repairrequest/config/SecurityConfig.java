package com.fixforward.repairrequest.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
        authenticationConverter.setJwtGrantedAuthoritiesConverter(this::extractAuthorities);

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/internal/v1/repair-requests/*/matching-snapshot")
                    .hasAuthority("SCOPE_matching.read")
                .requestMatchers(HttpMethod.GET,
                        "/internal/v1/repair-requests/*/notification-recipient")
                    .hasAuthority("SCOPE_notification.recipient.read")
                .requestMatchers(HttpMethod.POST, "/api/v1/repair-requests")
                    .hasRole("CUSTOMER")
                .requestMatchers(HttpMethod.GET,
                        "/api/v1/repair-requests", "/api/v1/repair-requests/**")
                    .hasRole("CUSTOMER")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(authenticationConverter)));

        return http.build();
    }

    Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        boolean internalServiceToken = "RS256".equals(jwt.getHeaders().get("alg"))
                && (jwt.getClaims().containsKey("client_id")
                    || jwt.getClaims().containsKey("scope")
                    || jwt.getClaims().containsKey("scp"));

        // Customer roles are accepted only from the existing HS256 token path.
        if (!internalServiceToken) {
            Object roles = jwt.getClaims().get("roles");
            if (roles instanceof Collection<?> roleValues) {
                roleValues.stream().filter(String.class::isInstance)
                        .map(String.class::cast)
                        .map(SimpleGrantedAuthority::new)
                        .forEach(authorities::add);
            } else if (roles instanceof String role) {
                authorities.add(new SimpleGrantedAuthority(role));
            }
        }

        // Machine scopes are accepted only from Identity's RS256 token path.
        if (internalServiceToken) {
            Object scopes = jwt.getClaims().get("scope");
            if (scopes == null) scopes = jwt.getClaims().get("scp");
            if (scopes instanceof String scopeString) {
                for (String scope : scopeString.split("\\s+")) {
                    if (!scope.isBlank()) {
                        authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope));
                    }
                }
            } else if (scopes instanceof Collection<?> scopeValues) {
                scopeValues.stream().filter(String.class::isInstance)
                        .map(String.class::cast)
                        .map(scope -> new SimpleGrantedAuthority("SCOPE_" + scope))
                        .forEach(authorities::add);
            }
        }
        return authorities;
    }
}
