package com.julesmeister.tipid.user;

import jakarta.validation.Valid;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

@Controller
public class CurrentUserController {

    private final UserProfileService userProfileService;
    private final ProfileEmailResolver profileEmailResolver;

    public CurrentUserController(
            UserProfileService userProfileService,
            ProfileEmailResolver profileEmailResolver
    ) {
        this.userProfileService = userProfileService;
        this.profileEmailResolver = profileEmailResolver;
    }

    @QueryMapping
    public UserProfile me(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return userProfileService
                .findProfile(jwt.getSubject())
                .map(profile -> withEmail(profile, jwt))
                .orElse(null);
    }

    @MutationMapping
    public UserProfile completeProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Argument
            @Valid
            CompleteProfileInput input
    ) {
        return userProfileService.completeProfile(
                jwt.getSubject(),
                profileEmailResolver.resolve(jwt).orElse(null),
                input
        );
    }

    private UserProfile withEmail(
            UserProfile profile,
            Jwt jwt
    ) {
        if (profile.email() != null && !profile.email().isBlank()) {
            return profile;
        }

        try {
            return profileEmailResolver
                    .resolve(jwt)
                    .map(email -> userProfileService.backfillEmail(profile, email))
                    .orElse(profile);
        } catch (RuntimeException exception) {
            return profile;
        }
    }
}
