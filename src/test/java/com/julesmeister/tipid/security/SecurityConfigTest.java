package com.julesmeister.tipid.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityConfigTest {

    private static final String ISSUER =
            "https://cognito-idp.ap-southeast-1.amazonaws.com/ap-southeast-1_testpool";
    private static final String CLIENT = "client-shared";

    private final OAuth2TokenValidator<Jwt> validator =
            SecurityConfig.tokenValidator(ISSUER, Set.of(CLIENT));

    private Jwt token(String tokenUse, String clientId, String issuer, long expiresInSeconds) {
        Instant now = Instant.now();
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "cognito-sub-123");
        claims.put("iss", issuer);
        claims.put("token_use", tokenUse);
        if (clientId != null) {
            claims.put("client_id", clientId);
        }
        return new Jwt("token", now.minusSeconds(7200), now.plusSeconds(expiresInSeconds),
                Map.of("alg", "RS256"), claims);
    }

    @Test
    void acceptsValidAccessTokenFromAllowedClient() {
        assertFalse(validator.validate(token("access", CLIENT, ISSUER, 3600)).hasErrors());
    }

    @Test
    void rejectsUnknownClient() {
        assertTrue(validator.validate(token("access", "other-client", ISSUER, 3600)).hasErrors());
    }

    @Test
    void rejectsTokenWithoutClientId() {
        assertTrue(validator.validate(token("access", null, ISSUER, 3600)).hasErrors());
    }

    @Test
    void rejectsIdToken() {
        assertTrue(validator.validate(token("id", CLIENT, ISSUER, 3600)).hasErrors());
    }

    @Test
    void rejectsWrongIssuer() {
        String other = "https://cognito-idp.ap-southeast-1.amazonaws.com/ap-southeast-1_other";
        assertTrue(validator.validate(token("access", CLIENT, other, 3600)).hasErrors());
    }

    @Test
    void rejectsExpiredToken() {
        assertTrue(validator.validate(token("access", CLIENT, ISSUER, -3600)).hasErrors());
    }

    @Test
    void acceptsAnyListedClient() {
        OAuth2TokenValidator<Jwt> two = SecurityConfig.tokenValidator(ISSUER, Set.of("a", "b"));
        assertFalse(two.validate(token("access", "b", ISSUER, 3600)).hasErrors());
    }

    @Test
    void parsesCommaSeparatedClientIds() {
        assertEquals(Set.of("a", "b"), SecurityConfig.parseClientIds(" a , b ,,"));
    }

    @Test
    void refusesAnEmptyClientIdList() {
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseClientIds(" , "));
    }
}
