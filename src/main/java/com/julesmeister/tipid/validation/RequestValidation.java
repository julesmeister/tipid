package com.julesmeister.tipid.validation;

import com.julesmeister.tipid.error.InvalidRequestException;

public final class RequestValidation {

    private RequestValidation() {
    }

    public static <T> T requirePresent(T value, String message) {
        if (value == null) {
            throw new InvalidRequestException(message);
        }
        return value;
    }

    public static String requireNotBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(message);
        }
        return value;
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new InvalidRequestException(message);
        }
    }
}
