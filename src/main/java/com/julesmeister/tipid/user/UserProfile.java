package com.julesmeister.tipid.user;

import java.time.Instant;

public record UserProfile(
        String id,
        String cognitoSubject,
        String username,
        String displayName,
        String email,
        Instant createdAt,
        Instant updatedAt
) {
}
