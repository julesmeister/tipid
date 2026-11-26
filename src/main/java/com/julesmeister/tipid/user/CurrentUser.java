package com.julesmeister.tipid.user;

public record CurrentUser(
        String id,
        String username,
        String email
) {
}
