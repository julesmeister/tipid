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

    public CurrentUserController(
            UserProfileService userProfileService
    ) {
        this.userProfileService =
                userProfileService;
    }

    @QueryMapping
    public UserProfile me(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return userProfileService
                .findProfile(
                        jwt.getSubject()
                )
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
                jwt.getClaimAsString("email"),
                input
        );
    }
}
