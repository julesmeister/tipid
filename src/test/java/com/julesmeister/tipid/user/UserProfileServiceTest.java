package com.julesmeister.tipid.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class UserProfileServiceTest {

    private static final Instant NOW =
            Instant.parse("2026-11-26T09:00:00Z");

    @Test
    void completesProfileFromAuthenticatedIdentity() {
        FakeRepository repository =
                new FakeRepository();

        UserProfileService service =
                new UserProfileService(
                        repository,
                        Clock.fixed(
                                NOW,
                                ZoneOffset.UTC
                        )
                );

        UserProfile profile =
                service.completeProfile(
                        "cognito-sub-123",
                        "Jules@Example.com",
                        new CompleteProfileInput(
                                "julesmeister",
                                "Jules"
                        )
                );

        assertEquals(
                "cognito-sub-123",
                profile.cognitoSubject()
        );

        assertEquals(
                "julesmeister",
                profile.username()
        );

        assertEquals(
                "Jules",
                profile.displayName()
        );

        assertEquals(
                "jules@example.com",
                profile.email()
        );

        assertEquals(NOW, profile.createdAt());
        assertEquals(NOW, profile.updatedAt());
        assertEquals(profile, repository.saved);
    }

    @Test
    void rejectsDuplicateProfile() {
        FakeRepository repository =
                new FakeRepository();

        repository.saved = new UserProfile(
                "user-1",
                "cognito-sub-123",
                "jules",
                "Jules",
                null,
                NOW,
                NOW
        );

        UserProfileService service =
                new UserProfileService(
                        repository,
                        Clock.fixed(
                                NOW,
                                ZoneOffset.UTC
                        )
                );

        assertThrows(
                UserProfileAlreadyExistsException.class,
                () -> service.completeProfile(
                        "cognito-sub-123",
                        null,
                        new CompleteProfileInput(
                                "another",
                                "Another"
                        )
                )
        );
    }

    private static class FakeRepository
            implements UserProfileRepository {

        private UserProfile saved;

        @Override
        public Optional<UserProfile>
                findByCognitoSubject(
                        String cognitoSubject
                ) {
            return Optional.ofNullable(saved)
                    .filter(profile ->
                            profile.cognitoSubject()
                                    .equals(
                                            cognitoSubject
                                    )
                    );
        }

        @Override
        public UserProfile create(
                UserProfile userProfile
        ) {
            saved = userProfile;
            return userProfile;
        }
    }
}
