package com.julesmeister.tipid.user;

public class UserProfileAlreadyExistsException
        extends RuntimeException {

    public UserProfileAlreadyExistsException() {
        super("A Tipid profile already exists for this account.");
    }
}
