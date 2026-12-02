package com.julesmeister.tipid.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

class DynamoDbUserProfileRepositoryTest {

    private static final Instant CREATED = Instant.parse("2026-11-26T09:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-11-27T09:00:00Z");
    private static final Map<String, AttributeValue> KEY = Map.of(
            "PK", value("IDENTITY#COGNITO#subject-1"),
            "SK", value("PROFILE"));

    private final DynamoDbClient client = Mockito.mock(DynamoDbClient.class);
    private final DynamoDbUserProfileRepository repository =
            new DynamoDbUserProfileRepository(client, "tipid");
    private final UserProfile profile =
            new UserProfile("user-1", "subject-1", "jules", "Jules",
                    "jules@example.com", CREATED, UPDATED);

    @Test
    void createsProfileUsingConditionalWriteAndExistingKeys() {
        assertSame(profile, repository.create(profile));

        ArgumentCaptor<PutItemRequest> request = ArgumentCaptor.forClass(PutItemRequest.class);
        verify(client).putItem(request.capture());
        assertEquals("tipid", request.getValue().tableName());
        assertEquals("attribute_not_exists(PK) AND attribute_not_exists(SK)",
                request.getValue().conditionExpression());
        assertEquals(Map.of(
                "PK", value("IDENTITY#COGNITO#subject-1"),
                "SK", value("PROFILE"),
                "entityType", value("USER_PROFILE"),
                "userId", value("user-1"),
                "cognitoSubject", value("subject-1"),
                "username", value("jules"),
                "displayName", value("Jules"),
                "email", value("jules@example.com"),
                "createdAt", value(CREATED.toString()),
                "updatedAt", value(UPDATED.toString())), request.getValue().item());
    }

    @Test
    void omitsMissingEmailFromStoredProfile() {
        UserProfile withoutEmail = new UserProfile("user-1", "subject-1", "jules", "Jules",
                null, CREATED, UPDATED);
        repository.create(withoutEmail);

        ArgumentCaptor<PutItemRequest> request = ArgumentCaptor.forClass(PutItemRequest.class);
        verify(client).putItem(request.capture());
        assertFalse(request.getValue().item().containsKey("email"));
    }

    @Test
    void mapsConditionalWriteFailureToDuplicateProfile() {
        when(client.putItem(any(PutItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.builder().message("duplicate").build());

        assertThrows(UserProfileAlreadyExistsException.class, () -> repository.create(profile));
        ArgumentCaptor<PutItemRequest> request = ArgumentCaptor.forClass(PutItemRequest.class);
        verify(client).putItem(request.capture());
        assertEquals("attribute_not_exists(PK) AND attribute_not_exists(SK)",
                request.getValue().conditionExpression());
    }

    @Test
    void readsProfileConsistentlyByCognitoSubject() {
        when(client.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(Map.of(
                        "userId", value("user-1"),
                        "cognitoSubject", value("subject-1"),
                        "username", value("jules"),
                        "displayName", value("Jules"),
                        "email", value("jules@example.com"),
                        "createdAt", value(CREATED.toString()),
                        "updatedAt", value(UPDATED.toString())))
                .build());

        assertEquals(profile, repository.findByCognitoSubject("subject-1").orElseThrow());
        ArgumentCaptor<GetItemRequest> request = ArgumentCaptor.forClass(GetItemRequest.class);
        verify(client).getItem(request.capture());
        assertEquals("tipid", request.getValue().tableName());
        assertEquals(KEY, request.getValue().key());
        assertEquals(Boolean.TRUE, request.getValue().consistentRead());
    }

    @Test
    void returnsEmptyWhenProfileDoesNotExist() {
        when(client.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());
        assertEquals(java.util.Optional.empty(), repository.findByCognitoSubject("subject-1"));
    }

    @Test
    void updatesEmailUsingExistingProfileKey() {
        UserProfile updated = repository.updateEmail(profile, "new@example.com", UPDATED);

        assertEquals("new@example.com", updated.email());
        assertEquals(CREATED, updated.createdAt());
        assertEquals(UPDATED, updated.updatedAt());
        ArgumentCaptor<UpdateItemRequest> request = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(client).updateItem(request.capture());
        assertEquals("tipid", request.getValue().tableName());
        assertEquals(KEY, request.getValue().key());
        assertEquals("attribute_exists(PK)", request.getValue().conditionExpression());
        assertEquals("SET #email = :email, #updatedAt = :updatedAt", request.getValue().updateExpression());
        assertEquals(Map.of("#email", "email", "#updatedAt", "updatedAt"),
                request.getValue().expressionAttributeNames());
        assertEquals(Map.of(":email", value("new@example.com"), ":updatedAt", value(UPDATED.toString())),
                request.getValue().expressionAttributeValues());
    }

    private static AttributeValue value(String value) {
        return AttributeValue.builder().s(value).build();
    }
}
