package com.julesmeister.tipid.user;

import java.time.Instant;
import java.util.Optional;

public interface UserProfileRepository {

    Optional<UserProfile> findByCognitoSubject(
            String cognitoSubject
    );

    UserProfile create(
            UserProfile userProfile
    );

    default UserProfile updateEmail(
            UserProfile profile,
            String email,
            Instant updatedAt
    ) {
        throw new UnsupportedOperationException(
                "Email updates are not supported by this repository."
        );
    }
}
