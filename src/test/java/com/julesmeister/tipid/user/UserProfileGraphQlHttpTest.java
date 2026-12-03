package com.julesmeister.tipid.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class UserProfileGraphQlHttpTest {

    private static final String SUBJECT = "cognito-sub-123";
    private static final Instant NOW = Instant.parse("2026-11-26T09:00:00Z");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UserProfileRepository repository;

    @BeforeEach
    void authenticateBearerToken() {
        Jwt jwt = Jwt.withTokenValue("valid-access-token")
                .header("alg", "RS256")
                .subject(SUBJECT)
                .claim("token_use", "access")
                .claim("email", "jules@example.com")
                .issuedAt(NOW)
                .expiresAt(NOW.plusSeconds(300))
                .build();
        when(jwtDecoder.decode("valid-access-token")).thenReturn(jwt);
    }

    @Test
    void rejectsUnauthenticatedGraphQlRequests() throws Exception {
        mvc.perform(post("/graphql")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"{ me { id } }\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsInvalidBearerToken() throws Exception {
        when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("Invalid token"));

        mvc.perform(post("/graphql")
                        .header("Authorization", "Bearer invalid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"{ me { id } }\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(repository);
    }

    @Test
    void authenticatedRequestResolvesMeForJwtSubject() throws Exception {
        UserProfile profile = new UserProfile(
                "user-1", SUBJECT, "jules", "Jules", "jules@example.com", NOW, NOW);
        when(repository.findByCognitoSubject(SUBJECT)).thenReturn(Optional.of(profile));

        mvc.perform(post("/graphql")
                        .header("Authorization", "Bearer valid-access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"{ me { id username displayName email } }\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andExpect(jsonPath("$.data.me.id").value("user-1"))
                .andExpect(jsonPath("$.data.me.username").value("jules"))
                .andExpect(jsonPath("$.data.me.displayName").value("Jules"))
                .andExpect(jsonPath("$.data.me.email").value("jules@example.com"));
        verify(repository).findByCognitoSubject(SUBJECT);
    }

    @ParameterizedTest
    @MethodSource("invalidInputs")
    void rejectsInvalidProfileInput(String username, String displayName) throws Exception {
        String query = mutation(username, displayName);

        mvc.perform(post("/graphql")
                        .header("Authorization", "Bearer valid-access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors[0]").exists());
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @MethodSource("missingRequiredFields")
    void rejectsMissingRequiredProfileFields(String input) throws Exception {
        String query = "{\"query\":\"mutation($input: CompleteProfileInput!) { "
                + "completeProfile(input: $input) { username } }\","
                + "\"variables\":{\"input\":" + input + "}}";

        mvc.perform(post("/graphql")
                        .header("Authorization", "Bearer valid-access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors[0]").exists());
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @MethodSource("validInputs")
    void acceptsProfileInputAtLengthBoundaries(String username, String displayName) throws Exception {
        when(repository.findByCognitoSubject(SUBJECT)).thenReturn(Optional.empty());
        when(repository.create(any())).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post("/graphql")
                        .header("Authorization", "Bearer valid-access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mutation(username, displayName)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andExpect(jsonPath("$.data.completeProfile.username").value(username))
                .andExpect(jsonPath("$.data.completeProfile.displayName").value(displayName));
        verify(repository).create(any());
    }

    private static Stream<Arguments> invalidInputs() {
        return Stream.of(
                Arguments.of(null, "Jules"),
                Arguments.of("", "Jules"),
                Arguments.of("   ", "Jules"),
                Arguments.of("ab", "Jules"),
                Arguments.of("a".repeat(31), "Jules"),
                Arguments.of("invalid-name", "Jules"),
                Arguments.of("jules", null),
                Arguments.of("jules", ""),
                Arguments.of("jules", "   "),
                Arguments.of("jules", "a".repeat(81))
        );
    }

    private static Stream<Arguments> validInputs() {
        return Stream.of(
                Arguments.of("a_1", "J"),
                Arguments.of("a".repeat(30), "a".repeat(80))
        );
    }

    private static Stream<String> missingRequiredFields() {
        return Stream.of("{\"displayName\":\"Jules\"}", "{\"username\":\"jules\"}");
    }

    private static String mutation(String username, String displayName) {
        return "{\"query\":\"mutation($input: CompleteProfileInput!) { "
                + "completeProfile(input: $input) { username displayName } }\","
                + "\"variables\":{\"input\":{\"username\":" + jsonString(username)
                + ",\"displayName\":" + jsonString(displayName) + "}}}";
    }

    private static String jsonString(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
