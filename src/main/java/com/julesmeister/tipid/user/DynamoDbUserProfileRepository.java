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

@Repository
public class DynamoDbUserProfileRepository
        implements UserProfileRepository {

    private static final String SORT_KEY = "PROFILE";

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
        Map<String, AttributeValue> key = Map.of(
                "PK",
                stringValue(
                        identityPartitionKey(
                                cognitoSubject
                        )
                ),
                "SK",
                stringValue(SORT_KEY)
        );

        Map<String, AttributeValue> item =
                dynamoDbClient.getItem(
                        GetItemRequest.builder()
                                .tableName(tableName)
                                .key(key)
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
            UserProfile userProfile
    ) {
        Map<String, AttributeValue> item =
                new HashMap<>();

        item.put(
                "PK",
                stringValue(
                        identityPartitionKey(
                                userProfile.cognitoSubject()
                        )
                )
        );

        item.put(
                "SK",
                stringValue(SORT_KEY)
        );

        item.put(
                "entityType",
                stringValue("USER_PROFILE")
        );

        item.put(
                "userId",
                stringValue(userProfile.id())
        );

        item.put(
                "cognitoSubject",
                stringValue(
                        userProfile.cognitoSubject()
                )
        );

        item.put(
                "username",
                stringValue(userProfile.username())
        );

        item.put(
                "normalizedUsername",
                stringValue(
                        userProfile.username()
                                .trim()
                                .toLowerCase()
                )
        );

        item.put(
                "displayName",
                stringValue(userProfile.displayName())
        );

        if (
                userProfile.email() != null &&
                !userProfile.email().isBlank()
        ) {
            item.put(
                    "email",
                    stringValue(userProfile.email())
            );
        }

        item.put(
                "createdAt",
                stringValue(
                        userProfile.createdAt().toString()
                )
        );

        item.put(
                "updatedAt",
                stringValue(
                        userProfile.updatedAt().toString()
                )
        );

        try {
            dynamoDbClient.putItem(
                    PutItemRequest.builder()
                            .tableName(tableName)
                            .item(item)
                            .conditionExpression(
                                    "attribute_not_exists(PK) " +
                                    "AND attribute_not_exists(SK)"
                            )
                            .build()
            );
        } catch (
                ConditionalCheckFailedException exception
        ) {
            throw new UserProfileAlreadyExistsException();
        }

        return userProfile;
    }

    private UserProfile toDomain(
            Map<String, AttributeValue> item
    ) {
        return new UserProfile(
                requiredString(item, "userId"),
                requiredString(item, "cognitoSubject"),
                requiredString(item, "username"),
                requiredString(item, "displayName"),
                optionalString(item, "email"),
                Instant.parse(
                        requiredString(item, "createdAt")
                ),
                Instant.parse(
                        requiredString(item, "updatedAt")
                )
        );
    }

    private String requiredString(
            Map<String, AttributeValue> item,
            String name
    ) {
        AttributeValue value = item.get(name);

        if (
                value == null ||
                value.s() == null ||
                value.s().isBlank()
        ) {
            throw new IllegalStateException(
                    "Required DynamoDB attribute is missing: " +
                    name
            );
        }

        return value.s();
    }

    private String optionalString(
            Map<String, AttributeValue> item,
            String name
    ) {
        AttributeValue value = item.get(name);

        return value == null
                ? null
                : value.s();
    }

    private AttributeValue stringValue(
            String value
    ) {
        return AttributeValue.builder()
                .s(value)
                .build();
    }

    private String identityPartitionKey(
            String cognitoSubject
    ) {
        return "IDENTITY#COGNITO#" + cognitoSubject;
    }
}
