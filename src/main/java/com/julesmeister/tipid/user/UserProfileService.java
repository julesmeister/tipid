package com.julesmeister.tipid.user;

import java.time.Clock;
import java.time.Instant;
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
        this(
                repository,
                Clock.systemUTC()
        );
    }

    UserProfileService(
            UserProfileRepository repository,
            Clock clock
    ) {
        this.repository = repository;
        this.clock = clock;
    }

    public UserProfile getRequiredProfile(
            String cognitoSubject
    ) {
        return repository
                .findByCognitoSubject(
                        cognitoSubject
                )
                .orElseThrow(
                        UserProfileNotFoundException::new
                );
    }

    public UserProfile completeProfile(
            String cognitoSubject,
            String email,
            CompleteProfileInput input
    ) {
        if (
                repository.findByCognitoSubject(
                        cognitoSubject
                ).isPresent()
        ) {
            throw new UserProfileAlreadyExistsException();
        }

        Instant now =
                clock.instant();

        UserProfile profile =
                new UserProfile(
                        UUID.randomUUID()
                                .toString(),
                        cognitoSubject,
                        input.username()
                                .trim(),
                        input.displayName()
                                .trim(),
                        normalizeEmail(
                                email
                        ),
                        now,
                        now
                );

        return repository.create(
                profile
        );
    }

    private String normalizeEmail(
            String email
    ) {
        if (
                email == null ||
                email.isBlank()
        ) {
            return null;
        }

        return email
                .trim()
                .toLowerCase();
    }
}
