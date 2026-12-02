package com.julesmeister.tipid.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.julesmeister.tipid.user.UserProfileAlreadyExistsException;
import com.julesmeister.tipid.user.UserProfileNotFoundException;
import com.julesmeister.tipid.user.UserProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@SpringBootTest
@AutoConfigureMockMvc
class GraphQlExceptionResolverHttpTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UserProfileService profileService;

    @MockitoBean
    private DynamoDbClient dynamoDbClient;

    @BeforeEach
    void setUp() {
        Instant now = Instant.parse("2026-11-26T09:00:00Z");
        when(jwtDecoder.decode("valid-access-token")).thenReturn(Jwt.withTokenValue("valid-access-token")
                .header("alg", "RS256")
                .subject("subject-1")
                .claim("token_use", "access")
                .claim("email", "jules@example.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build());
    }

    @Test
    void returnsValidationCodeAndInvalidFieldPath() throws Exception {
        execute("{\"query\":\"mutation { completeProfile(input: {username: \\\"ab\\\", "
                + "displayName: \\\"Jules\\\"}) { id } }\"}")
                .andExpect(jsonPath("$.errors[0].message").value("Input validation failed."))
                .andExpect(jsonPath("$.errors[0].extensions.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errors[0].extensions.fields[0]").value("completeProfile.input.username"));
        verifyNoInteractions(profileService);
    }

    @Test
    void returnsDuplicateProfileCode() throws Exception {
        when(profileService.completeProfile(anyString(), any(), any()))
                .thenThrow(new UserProfileAlreadyExistsException());

        execute("{\"query\":\"mutation { completeProfile(input: {username: \\\"jules\\\", "
                + "displayName: \\\"Jules\\\"}) { id } }\"}")
                .andExpect(jsonPath("$.errors[0].message").value("A Tipid profile already exists for this account."))
                .andExpect(jsonPath("$.errors[0].extensions.code").value("PROFILE_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errors[0].path[0]").value("completeProfile"));
    }

    @Test
    void returnsProfileNotFoundCode() throws Exception {
        when(profileService.findProfile("subject-1")).thenThrow(new UserProfileNotFoundException());

        execute("{\"query\":\"{ me { id } }\"}")
                .andExpect(jsonPath("$.errors[0].extensions.code").value("PROFILE_NOT_FOUND"))
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("NOT_FOUND"));
    }

    @Test
    void returnsPurchaseValidationErrorWithoutWriting() throws Exception {
        execute("{\"query\":\"mutation { pushPurchase(input: {id: \\\"\\\", "
                + "purchasedAtEpochDay: 1, currency: \\\"PHP\\\", source: \\\"MANUAL\\\", "
                + "createdAtEpochMillis: 1, items: [], observations: []}) { purchaseId } }\"}")
                .andExpect(jsonPath("$.errors[0].message").value("Purchase id is required."))
                .andExpect(jsonPath("$.errors[0].extensions.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("BAD_REQUEST"));
        verifyNoInteractions(dynamoDbClient);
    }

    @Test
    void masksUnexpectedErrors() throws Exception {
        when(profileService.findProfile("subject-1"))
                .thenThrow(new IllegalStateException("private database detail"));

        execute("{\"query\":\"{ me { id } }\"}")
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("private database detail"))));
    }

    private ResultActions execute(String body) throws Exception {
        return mvc.perform(post("/graphql")
                        .header("Authorization", "Bearer valid-access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }
}
