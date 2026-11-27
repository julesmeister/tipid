package com.julesmeister.tipid.user;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

@Repository
public class DynamoDbUserProfileRepository
        implements UserProfileRepository {

    private static final String PROFILE_SORT_KEY = "PROFILE";

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public DynamoDbUserProfileRepository(
            DynamoDbClient dynamoDbClient,
            @Value("${tipid.dynamodb.table-name}")
            String tableName
    ) {
        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    @Override
    public Optional<UserProfile> findByCognitoSubject(
            String cognitoSubject
    ) {
        Map<String, AttributeValue> item =
                dynamoDbClient.getItem(
                        GetItemRequest.builder()
                                .tableName(tableName)
                                .key(key(cognitoSubject))
                                .consistentRead(true)
                                .build()
                ).item();

        if (item == null || item.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(toDomain(item));
    }

    @Override
    public UserProfile create(
            UserProfile profile
    ) {
        Map<String, AttributeValue> item = new HashMap<>(key(profile.cognitoSubject()));

        item.put("entityType", stringValue("USER_PROFILE"));
        item.put("userId", stringValue(profile.id()));
        item.put("cognitoSubject", stringValue(profile.cognitoSubject()));
        item.put("username", stringValue(profile.username()));
        item.put("displayName", stringValue(profile.displayName()));

        if (profile.email() != null && !profile.email().isBlank()) {
            item.put("email", stringValue(profile.email()));
        }

        item.put("createdAt", stringValue(profile.createdAt().toString()));
        item.put("updatedAt", stringValue(profile.updatedAt().toString()));

        try {
            dynamoDbClient.putItem(
                    PutItemRequest.builder()
                            .tableName(tableName)
                            .item(item)
                            .conditionExpression(
                                    "attribute_not_exists(PK) AND attribute_not_exists(SK)"
                            )
                            .build()
            );
        } catch (ConditionalCheckFailedException exception) {
            throw new UserProfileAlreadyExistsException();
        }

        return profile;
    }

    @Override
    public UserProfile updateEmail(
            UserProfile profile,
            String email,
            Instant updatedAt
    ) {
        dynamoDbClient.updateItem(
                UpdateItemRequest.builder()
                        .tableName(tableName)
                        .key(key(profile.cognitoSubject()))
                        .conditionExpression("attribute_exists(PK)")
                        .updateExpression("SET #email = :email, #updatedAt = :updatedAt")
                        .expressionAttributeNames(
                                Map.of(
                                        "#email", "email",
                                        "#updatedAt", "updatedAt"
                                )
                        )
                        .expressionAttributeValues(
                                Map.of(
                                        ":email", stringValue(email),
                                        ":updatedAt", stringValue(updatedAt.toString())
                                )
                        )
                        .build()
        );

        return new UserProfile(
                profile.id(),
                profile.cognitoSubject(),
                profile.username(),
                profile.displayName(),
                email,
                profile.createdAt(),
                updatedAt
        );
    }

    private Map<String, AttributeValue> key(
            String cognitoSubject
    ) {
        return Map.of(
                "PK", stringValue("IDENTITY#COGNITO#" + cognitoSubject),
                "SK", stringValue(PROFILE_SORT_KEY)
        );
    }

    private UserProfile toDomain(
            Map<String, AttributeValue> item
    ) {
        return new UserProfile(
                required(item, "userId"),
                required(item, "cognitoSubject"),
                required(item, "username"),
                required(item, "displayName"),
                optional(item, "email"),
                Instant.parse(required(item, "createdAt")),
                Instant.parse(required(item, "updatedAt"))
        );
    }

    private String required(
            Map<String, AttributeValue> item,
            String name
    ) {
        AttributeValue value = item.get(name);

        if (value == null || value.s() == null || value.s().isBlank()) {
            throw new IllegalStateException("Missing DynamoDB attribute: " + name);
        }

        return value.s();
    }

    private String optional(
            Map<String, AttributeValue> item,
            String name
    ) {
        AttributeValue value = item.get(name);
        return value == null ? null : value.s();
    }

    private AttributeValue stringValue(
            String value
    ) {
        return AttributeValue.builder().s(value).build();
    }
}
