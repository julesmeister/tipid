package com.julesmeister.tipid.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class CognitoUserInfoClientTest {

    @Test
    void extractsEmailFromGetUserResponse() {
        String json =
                "{\"UserAttributes\":["
                        + "{\"Name\":\"sub\",\"Value\":\"abc-123\"},"
                        + "{\"Name\":\"email_verified\",\"Value\":\"true\"},"
                        + "{\"Name\":\"email\",\"Value\":\"jules@example.com\"}"
                        + "],\"Username\":\"abc-123\"}";

        assertEquals(
                Optional.of("jules@example.com"),
                CognitoUserInfoClient.extractEmail(json)
        );
    }

    @Test
    void handlesValueBeforeName() {
        String json =
                "{\"UserAttributes\":[{\"Value\":\"jules@example.com\",\"Name\":\"email\"}]}";

        assertEquals(
                Optional.of("jules@example.com"),
                CognitoUserInfoClient.extractEmail(json)
        );
    }

    @Test
    void returnsEmptyWhenNoEmailAttribute() {
        assertTrue(
                CognitoUserInfoClient.extractEmail(
                        "{\"UserAttributes\":[{\"Name\":\"sub\",\"Value\":\"abc\"}]}"
                ).isEmpty()
        );
        assertTrue(CognitoUserInfoClient.extractEmail(null).isEmpty());
    }
}
