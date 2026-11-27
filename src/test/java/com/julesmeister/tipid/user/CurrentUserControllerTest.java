package com.julesmeister.tipid.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class CurrentUserControllerTest {

    private static final Instant NOW = Instant.parse("2026-11-26T09:00:00Z");

    private final UserProfileService service = mock(UserProfileService.class);
    private final ProfileEmailResolver resolver = mock(ProfileEmailResolver.class);
    private final CurrentUserController controller = new CurrentUserController(service, resolver);

    private Jwt jwt() {
        return new Jwt(
                "token",
                NOW,
                NOW.plusSeconds(300),
                Map.of("alg", "RS256"),
                Map.of("sub", "cognito-sub-123", "token_use", "access")
        );
    }

    private UserProfile profile(String email) {
        return new UserProfile("user-1", "cognito-sub-123", "jules", "Jules", email, NOW, NOW);
    }

    @Test
    void meReturnsProfileWithEmailWithoutLookup() {
        UserProfile stored = profile("jules@example.com");
        when(service.findProfile("cognito-sub-123")).thenReturn(Optional.of(stored));

        assertEquals(stored, controller.me(jwt()));
        verifyNoInteractions(resolver);
    }

    @Test
    void meBackfillsMissingEmailFromCognito() {
        Jwt jwt = jwt();
        UserProfile stored = profile(null);
        UserProfile updated = profile("jules@example.com");

        when(service.findProfile("cognito-sub-123")).thenReturn(Optional.of(stored));
        when(resolver.resolve(jwt)).thenReturn(Optional.of("jules@example.com"));
        when(service.backfillEmail(stored, "jules@example.com")).thenReturn(updated);

        assertEquals(updated, controller.me(jwt));
    }

    @Test
    void meKeepsProfileWhenEmailCannotBeResolved() {
        Jwt jwt = jwt();
        UserProfile stored = profile(null);

        when(service.findProfile("cognito-sub-123")).thenReturn(Optional.of(stored));
        when(resolver.resolve(jwt)).thenReturn(Optional.empty());

        assertEquals(stored, controller.me(jwt));
        verify(service, never()).backfillEmail(any(), any());
    }

    @Test
    void meKeepsProfileWhenBackfillFails() {
        Jwt jwt = jwt();
        UserProfile stored = profile(null);

        when(service.findProfile("cognito-sub-123")).thenReturn(Optional.of(stored));
        when(resolver.resolve(jwt)).thenReturn(Optional.of("jules@example.com"));
        when(service.backfillEmail(stored, "jules@example.com")).thenThrow(new IllegalStateException("denied"));

        assertEquals(stored, controller.me(jwt));
    }

    @Test
    void meReturnsNullWhenProfileDoesNotExist() {
        when(service.findProfile("cognito-sub-123")).thenReturn(Optional.empty());

        assertNull(controller.me(jwt()));
    }

    @Test
    void completeProfileUsesResolvedEmailAndJwtSubject() {
        Jwt jwt = jwt();
        CompleteProfileInput input = new CompleteProfileInput("julesmeister", "Jules");
        UserProfile created = profile("jules@example.com");

        when(resolver.resolve(jwt)).thenReturn(Optional.of("jules@example.com"));
        when(service.completeProfile("cognito-sub-123", "jules@example.com", input)).thenReturn(created);

        assertEquals(created, controller.completeProfile(jwt, input));
        verify(service).completeProfile("cognito-sub-123", "jules@example.com", input);
    }
}
