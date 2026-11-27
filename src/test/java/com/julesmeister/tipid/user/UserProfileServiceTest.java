package com.julesmeister.tipid.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class UserProfileServiceTest {

    private static final Instant CREATED = Instant.parse("2026-11-26T09:00:00Z");
    private static final Instant NOW = Instant.parse("2026-11-27T09:00:00Z");

    private UserProfileService service(FakeRepository repository) {
        return new UserProfileService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private UserProfile profile(String email) {
        return new UserProfile("user-1", "cognito-sub-123", "jules", "Jules", email, CREATED, CREATED);
    }

    @Test
    void completesProfileFromAuthenticatedIdentity() {
        FakeRepository repository = new FakeRepository();

        UserProfile created = service(repository).completeProfile(
                "cognito-sub-123",
                "Jules@Example.com",
                new CompleteProfileInput("julesmeister", "Jules")
        );

        assertEquals("cognito-sub-123", created.cognitoSubject());
        assertEquals("julesmeister", created.username());
        assertEquals("jules@example.com", created.email());
        assertEquals(NOW, created.createdAt());
        assertEquals(created, repository.saved);
    }

    @Test
    void rejectsDuplicateProfile() {
        FakeRepository repository = new FakeRepository();
        repository.saved = profile(null);

        assertThrows(
                UserProfileAlreadyExistsException.class,
                () -> service(repository).completeProfile(
                        "cognito-sub-123",
                        null,
                        new CompleteProfileInput("another", "Another")
                )
        );
    }

    @Test
    void backfillsMissingEmailNormalizedWithNewTimestamp() {
        FakeRepository repository = new FakeRepository();
        repository.saved = profile(null);

        UserProfile updated = service(repository).backfillEmail(repository.saved, " Jules@Example.com ");

        assertEquals("jules@example.com", updated.email());
        assertEquals(NOW, updated.updatedAt());
        assertEquals(CREATED, updated.createdAt());
        assertEquals(updated, repository.saved);
    }

    @Test
    void neverOverwritesAnExistingEmail() {
        FakeRepository repository = new FakeRepository();
        UserProfile existing = profile("kept@example.com");
        repository.saved = existing;

        assertSame(existing, service(repository).backfillEmail(existing, "other@example.com"));
        assertEquals(0, repository.updateCalls);
    }

    @Test
    void ignoresBlankEmail() {
        FakeRepository repository = new FakeRepository();
        UserProfile existing = profile(null);

        assertSame(existing, service(repository).backfillEmail(existing, "  "));
        assertEquals(0, repository.updateCalls);
    }

    private static class FakeRepository implements UserProfileRepository {

        private UserProfile saved;
        private int updateCalls;

        @Override
        public Optional<UserProfile> findByCognitoSubject(String cognitoSubject) {
            return Optional.ofNullable(saved)
                    .filter(profile -> profile.cognitoSubject().equals(cognitoSubject));
        }

        @Override
        public UserProfile create(UserProfile profile) {
            saved = profile;
            return profile;
        }

        @Override
        public UserProfile updateEmail(UserProfile profile, String email, Instant updatedAt) {
            updateCalls++;
            saved = new UserProfile(
                    profile.id(),
                    profile.cognitoSubject(),
                    profile.username(),
                    profile.displayName(),
                    email,
                    profile.createdAt(),
                    updatedAt
            );
            return saved;
        }
    }
}
