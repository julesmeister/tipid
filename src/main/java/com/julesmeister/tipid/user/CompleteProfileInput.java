package com.julesmeister.tipid.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompleteProfileInput(
        @NotBlank
        @Size(min = 3, max = 30)
        @Pattern(
                regexp = "^[A-Za-z0-9_]+$",
                message = "Username may contain only letters, numbers, and underscores."
        )
        String username,

        @NotBlank
        @Size(min = 1, max = 80)
        String displayName
) {
}
