package com.fixforward.repairrequest.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityConfigTest {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void acceptsCustomerRoleFromIdentityRs256TokenWithoutMachineClaims() {
        Jwt jwt = Jwt.withTokenValue("customer-token")
                .header("alg", "RS256")
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .build();

        assertThat(authorities(jwt)).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void acceptsMatchingScopeOnlyFromRs256MachineToken() {
        Jwt jwt = Jwt.withTokenValue("machine-token")
                .header("alg", "RS256")
                .claim("client_id", "fixforward-service-client")
                .claim("scope", "matching.read")
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .build();

        assertThat(authorities(jwt)).extracting(GrantedAuthority::getAuthority)
                .containsExactly("SCOPE_matching.read");
    }

    private List<GrantedAuthority> authorities(Jwt jwt) {
        return securityConfig.extractAuthorities(jwt).stream().toList();
    }
}
