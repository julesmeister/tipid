package com.julesmeister.tipid.purchase;

import static com.julesmeister.tipid.purchase.PurchaseSyncModels.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.julesmeister.tipid.error.InvalidRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;

@Repository
class DynamoDbPurchaseSyncRepository {

    private static final String PURCHASE_PREFIX = "PURCHASE#";

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    DynamoDbPurchaseSyncRepository(
            DynamoDbClient dynamoDbClient,
            @Value("${tipid.dynamodb.table-name}")
            String tableName
    ) {
        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    void putGraph(
            String subject,
            PurchaseInput input,
            long updatedAt
    ) {
        validate(input);

        String pk = ownerPk(subject);
        String purchaseSk = PURCHASE_PREFIX + input.id();

        List<TransactWriteItem> writes = new ArrayList<>();

        writes.add(
                put(
                        purchaseItem(
                                pk,
                                purchaseSk,
                                input,
                                updatedAt
                        )
                )
        );

        for (PurchaseItemInput item : input.items()) {
            writes.add(
                    put(
                            purchaseLineItem(
                                    pk,
                                    purchaseSk,
                                    item,
                                    updatedAt
                            )
                    )
            );
        }

        for (PriceObservationInput observation : input.observations()) {
            writes.add(
                    put(
                            observationItem(
                                    pk,
                                    purchaseSk,
                                    observation,
                                    updatedAt
                            )
                    )
            );
        }

        if (writes.size() > 100) {
            throw new InvalidRequestException(
                    "A purchase sync graph may contain at most 99 child records."
            );
        }

        dynamoDbClient.transactWriteItems(
                TransactWriteItemsRequest.builder()
                        .transactItems(writes)
                        .clientRequestToken(java.util.UUID.nameUUIDFromBytes((subject + "|" + input.id() + "|" + updatedAt).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString())
                        .build()
        );
    }

    List<PurchaseRecord> findAll(
            String subject
    ) {
        String pk = ownerPk(subject);

        List<Map<String, AttributeValue>> rows =
                dynamoDbClient.query(
                        QueryRequest.builder()
                                .tableName(tableName)
                                .keyConditionExpression(
                                        "PK = :pk AND begins_with(SK, :prefix)"
                                )
                                .expressionAttributeValues(
                                        Map.of(
                                                ":pk", s(pk),
                                                ":prefix", s(PURCHASE_PREFIX)
                                        )
                                )
                                .consistentRead(true)
                                .build()
                ).items();

        Map<String, PurchaseBuilder> purchases =
                new HashMap<>();

        for (Map<String, AttributeValue> row : rows) {
            String entityType =
                    required(row, "entityType");

            String purchaseId =
                    required(row, "purchaseId");

            PurchaseBuilder builder =
                    purchases.computeIfAbsent(
                            purchaseId,
                            ignored ->
                                    new PurchaseBuilder(
                                            purchaseId
                                    )
                    );

            switch (entityType) {
                case "PURCHASE" ->
                        builder.purchase = row;
                case "PURCHASE_ITEM" ->
                        builder.items.add(row);
                case "PRICE_OBSERVATION" ->
                        builder.observations.add(row);
                default -> {
                }
            }
        }

        return purchases.values()
                .stream()
                .filter(builder ->
                        builder.purchase != null
                )
                .map(this::toRecord)
                .sorted(
                        Comparator.comparingDouble(
                                PurchaseRecord::createdAtEpochMillis
                        ).reversed()
                )
                .toList();
    }

    private TransactWriteItem put(
            Map<String, AttributeValue> item
    ) {
        return TransactWriteItem.builder()
                .put(
                        software.amazon.awssdk.services.dynamodb.model.Put.builder()
                                .tableName(tableName)
                                .item(item)
                                .build()
                )
                .build();
    }

    private Map<String, AttributeValue> purchaseItem(
            String pk,
            String purchaseSk,
            PurchaseInput input,
            long updatedAt
    ) {
        Map<String, AttributeValue> row =
                base(
                        pk,
                        purchaseSk,
                        purchaseSk,
                        "PURCHASE",
                        input.id(),
                        updatedAt
                );

        optional(row, "storeName", input.storeName());
        row.put(
                "purchasedAtEpochDay",
                n(input.purchasedAtEpochDay())
        );
        row.put("currency", s(input.currency()));
        optionalNumber(
                row,
                "declaredTotal",
                input.declaredTotal()
        );
        row.put("source", s(input.source()));
        row.put(
                "createdAtEpochMillis",
                n(input.createdAtEpochMillis())
        );

        return row;
    }

    private Map<String, AttributeValue> purchaseLineItem(
            String pk,
            String purchaseSk,
            PurchaseItemInput input,
            long updatedAt
    ) {
        Map<String, AttributeValue> row =
                base(
                        pk,
                        purchaseSk + "#ITEM#" + input.id(),
                        purchaseSk,
                        "PURCHASE_ITEM",
                        input.purchaseId(),
                        updatedAt
                );

        row.put("id", s(input.id()));
        optional(
                row,
                "pantryItemId",
                input.pantryItemId()
        );
        row.put("name", s(input.name()));
        row.put(
                "normalizedName",
                s(input.normalizedName())
        );
        row.put("quantity", n(input.quantity()));
        row.put("unit", s(input.unit()));
        row.put("category", s(input.category()));
        optionalNumber(
                row,
                "linePrice",
                input.linePrice()
        );
        optionalNumber(
                row,
                "estimatedShelfLifeDays",
                input.estimatedShelfLifeDays()
        );
        optionalNumber(
                row,
                "estimatedExpiryEpochDay",
                input.estimatedExpiryEpochDay()
        );

        return row;
    }

    private Map<String, AttributeValue> observationItem(
            String pk,
            String purchaseSk,
            PriceObservationInput input,
            long updatedAt
    ) {
        Map<String, AttributeValue> row =
                base(
                        pk,
                        purchaseSk + "#PRICE#" + input.id(),
                        purchaseSk,
                        "PRICE_OBSERVATION",
                        input.purchaseId(),
                        updatedAt
                );

        row.put("id", s(input.id()));
        row.put(
                "purchaseItemId",
                s(input.purchaseItemId())
        );
        row.put(
                "normalizedName",
                s(input.normalizedName())
        );
        row.put(
                "displayName",
                s(input.displayName())
        );
        row.put(
                "storeName",
                s(input.storeName())
        );
        row.put("currency", s(input.currency()));
        row.put(
                "packQuantity",
                n(input.packQuantity())
        );
        row.put("unit", s(input.unit()));
        row.put(
                "packPrice",
                n(input.packPrice())
        );
        row.put(
                "unitPrice",
                n(input.unitPrice())
        );
        row.put(
                "observedAtEpochDay",
                n(input.observedAtEpochDay())
        );
        row.put(
                "createdAtEpochMillis",
                n(input.createdAtEpochMillis())
        );

        return row;
    }

    private Map<String, AttributeValue> base(
            String pk,
            String sk,
            String purchaseSk,
            String type,
            String purchaseId,
            long updatedAt
    ) {
        Map<String, AttributeValue> row =
                new HashMap<>();

        row.put("PK", s(pk));
        row.put("SK", s(sk));
        row.put("purchaseSk", s(purchaseSk));
        row.put("entityType", s(type));
        row.put("purchaseId", s(purchaseId));
        row.put(
                "updatedAtEpochMillis",
                n(updatedAt)
        );

        return row;
    }

    private PurchaseRecord toRecord(
            PurchaseBuilder builder
    ) {
        Map<String, AttributeValue> purchase =
                builder.purchase;

        List<PurchaseItemRecord> items =
                builder.items.stream()
                        .map(this::toItem)
                        .toList();

        List<PriceObservationRecord> observations =
                builder.observations.stream()
                        .map(this::toObservation)
                        .toList();

        return new PurchaseRecord(
                required(purchase, "purchaseId"),
                optional(purchase, "storeName"),
                requiredDouble(
                        purchase,
                        "purchasedAtEpochDay"
                ),
                required(purchase, "currency"),
                optionalDouble(
                        purchase,
                        "declaredTotal"
                ),
                required(purchase, "source"),
                requiredDouble(
                        purchase,
                        "createdAtEpochMillis"
                ),
                items,
                observations
        );
    }

    private PurchaseItemRecord toItem(
            Map<String, AttributeValue> row
    ) {
        return new PurchaseItemRecord(
                required(row, "id"),
                required(row, "purchaseId"),
                optional(row, "pantryItemId"),
                required(row, "name"),
                required(row, "normalizedName"),
                requiredDouble(row, "quantity"),
                required(row, "unit"),
                required(row, "category"),
                optionalDouble(row, "linePrice"),
                optionalDouble(
                        row,
                        "estimatedShelfLifeDays"
                ),
                optionalDouble(
                        row,
                        "estimatedExpiryEpochDay"
                )
        );
    }

    private PriceObservationRecord toObservation(
            Map<String, AttributeValue> row
    ) {
        return new PriceObservationRecord(
                required(row, "id"),
                required(row, "purchaseId"),
                required(row, "purchaseItemId"),
                required(row, "normalizedName"),
                required(row, "displayName"),
                required(row, "storeName"),
                required(row, "currency"),
                requiredDouble(row, "packQuantity"),
                required(row, "unit"),
                requiredDouble(row, "packPrice"),
                requiredDouble(row, "unitPrice"),
                requiredDouble(
                        row,
                        "observedAtEpochDay"
                ),
                requiredDouble(
                        row,
                        "createdAtEpochMillis"
                )
        );
    }

    private void validate(
            PurchaseInput input
    ) {
        if (input == null) {
            throw new InvalidRequestException(
                    "Purchase input is required."
            );
        }

        if (
                input.id() == null ||
                input.id().isBlank()
        ) {
            throw new InvalidRequestException(
                    "Purchase id is required."
            );
        }

        if (
                input.currency() == null ||
                input.currency().isBlank()
        ) {
            throw new InvalidRequestException(
                    "Purchase currency is required."
            );
        }

        for (PurchaseItemInput item : input.items()) {
            if (!input.id().equals(item.purchaseId())) {
                throw new InvalidRequestException(
                        "Purchase item belongs to another purchase."
                );
            }
        }

        for (
                PriceObservationInput observation :
                        input.observations()
        ) {
            if (
                    !input.id().equals(
                            observation.purchaseId()
                    )
            ) {
                throw new InvalidRequestException(
                        "Price observation belongs to another purchase."
                );
            }
        }
    }

    private String ownerPk(
            String subject
    ) {
        return "IDENTITY#COGNITO#" + subject;
    }

    private String en(String subject, String purchaseId, long updatedAt) {
        String key = subject + "|" + purchaseId + "|" + updatedAt;
        return java.util.UUID.nameUUIDFromBytes(
                key.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    private AttributeValue s(
            String value
    ) {
        return AttributeValue.builder()
                .s(value)
                .build();
    }

    private AttributeValue n(
            double value
    ) {
        return AttributeValue.builder()
                .n(Double.toString(value))
                .build();
    }

    private void optional(
            Map<String, AttributeValue> row,
            String name,
            String value
    ) {
        if (value != null && !value.isBlank()) {
            row.put(name, s(value));
        }
    }

    private void optionalNumber(
            Map<String, AttributeValue> row,
            String name,
            Double value
    ) {
        if (value != null) {
            row.put(name, n(value));
        }
    }

    private String required(
            Map<String, AttributeValue> row,
            String name
    ) {
        AttributeValue value = row.get(name);

        if (
                value == null ||
                value.s() == null
        ) {
            throw new IllegalStateException(
                    "Missing DynamoDB attribute: " +
                            name
            );
        }

        return value.s();
    }

    private String optional(
            Map<String, AttributeValue> row,
            String name
    ) {
        AttributeValue value = row.get(name);
        return value == null ? null : value.s();
    }

    private double requiredDouble(
            Map<String, AttributeValue> row,
            String name
    ) {
        AttributeValue value = row.get(name);

        if (
                value == null ||
                value.n() == null
        ) {
            throw new IllegalStateException(
                    "Missing DynamoDB number: " +
                            name
            );
        }

        return Double.parseDouble(value.n());
    }

    private Double optionalDouble(
            Map<String, AttributeValue> row,
            String name
    ) {
        AttributeValue value = row.get(name);

        return value == null ||
                value.n() == null
                ? null
                : Double.valueOf(value.n());
    }

    private static class PurchaseBuilder {
        private final String id;
        private Map<String, AttributeValue> purchase;
        private final List<Map<String, AttributeValue>>
                items = new ArrayList<>();
        private final List<Map<String, AttributeValue>>
                observations = new ArrayList<>();

        private PurchaseBuilder(
                String id
        ) {
            this.id = id;
        }
    }
}
