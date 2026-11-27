package com.julesmeister.tipid.user;

import java.util.Optional;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Resolves the authenticated user's email from trusted sources only:
 * the token's email claim when present, otherwise Cognito GetUser.
 */
@Component
public class ProfileEmailResolver {

    private final CognitoUserInfoClient cognitoUserInfoClient;

    public ProfileEmailResolver(
            CognitoUserInfoClient cognitoUserInfoClient
    ) {
        this.cognitoUserInfoClient = cognitoUserInfoClient;
    }

    public Optional<String> resolve(
            Jwt jwt
    ) {
        String claim = jwt.getClaimAsString("email");

        if (claim != null && !claim.isBlank()) {
            return Optional.of(claim.trim());
        }

        try {
            return cognitoUserInfoClient.fetchEmail(jwt.getTokenValue());
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }
}
