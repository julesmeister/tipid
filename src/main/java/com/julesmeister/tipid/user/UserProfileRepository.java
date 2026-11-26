package com.julesmeister.tipid.user;

import java.util.Optional;

public interface UserProfileRepository {

    Optional<UserProfile> findByCognitoSubject(
            String cognitoSubject
    );

    UserProfile create(
            UserProfile userProfile
    );
}
