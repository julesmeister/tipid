package com.julesmeister.tipid.user;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Reads the signed-in user's attributes from Cognito with GetUser.
 *
 * GetUser is authorized by the user's own access token, so no AWS
 * credentials or IAM permissions are needed. The access token only
 * carries the subject, so this is how the backend learns the verified
 * email address without trusting a client-supplied value.
 */
@Component
public class CognitoUserInfoClient {

    private static final Pattern ATTRIBUTE = Pattern.compile("\\{[^{}]*\\}");
    private static final Pattern NAME = Pattern.compile("\"Name\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern VALUE = Pattern.compile("\"Value\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final HttpClient httpClient;
    private final URI endpoint;

    @Autowired
    public CognitoUserInfoClient(
            @Value("${tipid.aws.region}")
            String region
    ) {
        this(
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .build(),
                URI.create("https://cognito-idp." + region + ".amazonaws.com/")
        );
    }

    CognitoUserInfoClient(
            HttpClient httpClient,
            URI endpoint
    ) {
        this.httpClient = httpClient;
        this.endpoint = endpoint;
    }

    public Optional<String> fetchEmail(
            String accessToken
    ) {
        if (accessToken == null || accessToken.isBlank()) {
            return Optional.empty();
        }

        String body = "{\"AccessToken\":\"" + accessToken.replace("\"", "") + "\"}";

        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/x-amz-json-1.1")
                .header("X-Amz-Target", "AWSCognitoIdentityProviderService.GetUser")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                return Optional.empty();
            }

            return extractEmail(response.body());
        } catch (IOException exception) {
            return Optional.empty();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    static Optional<String> extractEmail(
            String json
    ) {
        if (json == null) {
            return Optional.empty();
        }

        Matcher objects = ATTRIBUTE.matcher(json);

        while (objects.find()) {
            String attribute = objects.group();
            Matcher name = NAME.matcher(attribute);

            if (name.find() && "email".equals(name.group(1))) {
                Matcher value = VALUE.matcher(attribute);

                if (value.find()) {
                    String email = value.group(1)
                            .replace("\\\"", "\"")
                            .replace("\\\\", "\\")
                            .trim();

                    if (!email.isEmpty()) {
                        return Optional.of(email);
                    }
                }
            }
        }

        return Optional.empty();
    }
}
