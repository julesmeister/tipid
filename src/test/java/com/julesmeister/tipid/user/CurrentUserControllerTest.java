package com.julesmeister.tipid.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class CurrentUserControllerTest {

    @Test
    void meUsesAuthenticatedCognitoSubject() {
        UserProfileService service =
                org.mockito.Mockito.mock(
                        UserProfileService.class
                );

        Instant now =
                Instant.parse(
                        "2026-11-26T09:00:00Z"
                );

        UserProfile expected = new UserProfile(
                "user-1",
                "cognito-sub-123",
                "jules",
                "Jules",
                null,
                now,
                now
        );

        when(
                service.findProfile(
                        "cognito-sub-123"
                )
        ).thenReturn(
                Optional.of(expected)
        );

        CurrentUserController controller =
                new CurrentUserController(service);

        UserProfile actual =
                controller.me(jwt(now));

        assertEquals(expected, actual);

        verify(service).findProfile(
                "cognito-sub-123"
        );
    }

    @Test
    void meReturnsNullWhenProfileDoesNotExist() {
        UserProfileService service =
                org.mockito.Mockito.mock(
                        UserProfileService.class
                );

        Instant now =
                Instant.parse(
                        "2026-11-26T09:00:00Z"
                );

        when(
                service.findProfile(
                        "cognito-sub-123"
                )
        ).thenReturn(Optional.empty());

        CurrentUserController controller =
                new CurrentUserController(service);

        assertNull(
                controller.me(jwt(now))
        );
    }

    @Test
    void completeProfileUsesJwtIdentity() {
        UserProfileService service =
                org.mockito.Mockito.mock(
                        UserProfileService.class
                );

        Instant now =
                Instant.parse(
                        "2026-11-26T09:00:00Z"
                );

        CompleteProfileInput input =
                new CompleteProfileInput(
                        "julesmeister",
                        "Jules"
                );

        UserProfile expected = new UserProfile(
                "user-1",
                "cognito-sub-123",
                "julesmeister",
                "Jules",
                "jules@example.com",
                now,
                now
        );

        when(
                service.completeProfile(
                        "cognito-sub-123",
                        "jules@example.com",
                        input
                )
        ).thenReturn(expected);

        CurrentUserController controller =
                new CurrentUserController(service);

        assertEquals(
                expected,
                controller.completeProfile(
                        jwtWithEmail(now),
                        input
                )
        );

        verify(service).completeProfile(
                "cognito-sub-123",
                "jules@example.com",
                input
        );
    }

    private Jwt jwt(
            Instant now
    ) {
        return new Jwt(
                "token",
                now,
                now.plusSeconds(300),
                Map.of("alg", "RS256"),
                Map.of(
                        "sub",
                        "cognito-sub-123",
                        "token_use",
                        "access"
                )
        );
    }

    private Jwt jwtWithEmail(
            Instant now
    ) {
        return new Jwt(
                "token",
                now,
                now.plusSeconds(300),
                Map.of("alg", "RS256"),
                Map.of(
                        "sub",
                        "cognito-sub-123",
                        "email",
                        "jules@example.com",
                        "token_use",
                        "access"
                )
        );
    }
}
