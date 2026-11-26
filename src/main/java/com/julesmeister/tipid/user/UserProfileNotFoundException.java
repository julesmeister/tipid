package com.julesmeister.tipid.user;

public class UserProfileNotFoundException
        extends RuntimeException {

    public UserProfileNotFoundException() {
        super("No Tipid profile exists for this account.");
    }
}
