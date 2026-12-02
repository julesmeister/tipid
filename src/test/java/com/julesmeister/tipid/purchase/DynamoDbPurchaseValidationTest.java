package com.julesmeister.tipid.purchase;

import static com.julesmeister.tipid.purchase.PurchaseSyncModels.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.julesmeister.tipid.error.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;

class DynamoDbPurchaseValidationTest {

    private final DynamoDbClient client = Mockito.mock(DynamoDbClient.class);
    private final DynamoDbPurchaseSyncRepository repository = new DynamoDbPurchaseSyncRepository(client, "tipid");

    @ParameterizedTest
    @MethodSource("invalidPurchases")
    void rejectsInvalidInputBeforeWriting(PurchaseInput input, String message) {
        assertEquals(message, assertThrows(InvalidRequestException.class,
                () -> repository.putGraph("subject", input, 1)).getMessage());
        verifyNoInteractions(client);
    }

    @Test
    void acceptsNinetyNineChildRecords() {
        repository.putGraph("subject", input("purchase", "PHP", items(99), List.of()), 1);
        ArgumentCaptor<TransactWriteItemsRequest> request = ArgumentCaptor.forClass(TransactWriteItemsRequest.class);
        verify(client).transactWriteItems(request.capture());
        assertEquals(100, request.getValue().transactItems().size());
    }

    @Test
    void rejectsOneHundredChildRecordsBeforeWriting() {
        assertEquals("A purchase sync graph may contain at most 99 child records.",
                assertThrows(InvalidRequestException.class,
                        () -> repository.putGraph("subject", input("purchase", "PHP", items(100), List.of()), 1))
                        .getMessage());
        verifyNoInteractions(client);
    }

    private static Stream<Arguments> invalidPurchases() {
        PriceObservationInput otherObservation = new PriceObservationInput(
                "observation", "other", "item", "rice", "Rice", "Store", "PHP",
                1, "kg", 1, 1, 1, 1);
        return Stream.of(
                Arguments.of(null, "Purchase input is required."),
                Arguments.of(input(null, "PHP", List.of(), List.of()), "Purchase id is required."),
                Arguments.of(input(" ", "PHP", List.of(), List.of()), "Purchase id is required."),
                Arguments.of(input("purchase", null, List.of(), List.of()), "Purchase currency is required."),
                Arguments.of(input("purchase", " ", List.of(), List.of()), "Purchase currency is required."),
                Arguments.of(input("purchase", "PHP", List.of(item("other", "item")), List.of()),
                        "Purchase item belongs to another purchase."),
                Arguments.of(input("purchase", "PHP", List.of(), List.of(otherObservation)),
                        "Price observation belongs to another purchase.")
        );
    }

    private static PurchaseInput input(String id, String currency, List<PurchaseItemInput> items,
            List<PriceObservationInput> observations) {
        return new PurchaseInput(id, "Store", 1, currency, null, "MANUAL", 1, items, observations);
    }

    private static List<PurchaseItemInput> items(int count) {
        return IntStream.range(0, count)
                .mapToObj(index -> item("purchase", "item-" + index))
                .toList();
    }

    private static PurchaseItemInput item(String purchaseId, String id) {
        return new PurchaseItemInput(id, purchaseId, null, "Rice", "rice", 1, "kg",
                "food", null, null, null);
    }
}
