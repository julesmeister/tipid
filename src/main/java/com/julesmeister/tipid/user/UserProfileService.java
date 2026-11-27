package com.julesmeister.tipid.user;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserProfileService {

    private final UserProfileRepository repository;
    private final Clock clock;

    @Autowired
    public UserProfileService(
            UserProfileRepository repository
    ) {
        this(repository, Clock.systemUTC());
    }

    UserProfileService(
            UserProfileRepository repository,
            Clock clock
    ) {
        this.repository = repository;
        this.clock = clock;
    }

    public Optional<UserProfile> findProfile(
            String cognitoSubject
    ) {
        return repository.findByCognitoSubject(cognitoSubject);
    }

    public UserProfile getRequiredProfile(
            String cognitoSubject
    ) {
        return findProfile(cognitoSubject)
                .orElseThrow(UserProfileNotFoundException::new);
    }

    public UserProfile completeProfile(
            String cognitoSubject,
            String email,
            CompleteProfileInput input
    ) {
        if (repository.findByCognitoSubject(cognitoSubject).isPresent()) {
            throw new UserProfileAlreadyExistsException();
        }

        Instant now = clock.instant();

        UserProfile profile = new UserProfile(
                UUID.randomUUID().toString(),
                cognitoSubject,
                input.username().trim(),
                input.displayName().trim(),
                normalizeEmail(email),
                now,
                now
        );

        return repository.create(profile);
    }

    /**
     * Stores a trusted email on a profile that was created without one.
     * Existing emails are never overwritten.
     */
    public UserProfile backfillEmail(
            UserProfile profile,
            String email
    ) {
        String normalized = normalizeEmail(email);

        if (normalized == null) {
            return profile;
        }

        if (profile.email() != null && !profile.email().isBlank()) {
            return profile;
        }

        return repository.updateEmail(profile, normalized, clock.instant());
    }

    private String normalizeEmail(
            String email
    ) {
        if (email == null || email.isBlank()) {
            return null;
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }
}
