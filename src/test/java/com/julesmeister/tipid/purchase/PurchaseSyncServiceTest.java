package com.julesmeister.tipid.purchase;

import static com.julesmeister.tipid.purchase.PurchaseSyncModels.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PurchaseSyncServiceTest {

    @Test
    void pushScopesWriteToJwtSubject() {
        DynamoDbPurchaseSyncRepository repository =
                Mockito.mock(
                        DynamoDbPurchaseSyncRepository.class
                );

        Clock clock =
                Clock.fixed(
                        Instant.parse(
                                "2026-11-28T01:00:00Z"
                        ),
                        ZoneOffset.UTC
                );

        PurchaseSyncService service =
                new PurchaseSyncService(
                        repository,
                        clock
                );

        PurchaseInput input =
                new PurchaseInput(
                        "purchase-1",
                        "SM",
                        20785.0,
                        "PHP",
                        100.0,
                        "PASTED_AI_RECEIPT",
                        1000.0,
                        List.of(),
                        List.of()
                );

        PushResult result =
                service.push(
                        "cognito-sub-123",
                        input
                );

        assertEquals(
                "purchase-1",
                result.purchaseId()
        );

        verify(repository).putGraph(
                "cognito-sub-123",
                input,
                clock.millis()
        );
    }

    @Test
    void pullScopesReadToJwtSubject() {
        DynamoDbPurchaseSyncRepository repository =
                Mockito.mock(
                        DynamoDbPurchaseSyncRepository.class
                );

        Mockito.when(
                repository.findAll(
                        "cognito-sub-123"
                )
        ).thenReturn(
                List.of()
        );

        PurchaseSyncService service =
                new PurchaseSyncService(
                        repository
                );

        assertEquals(
                0,
                service.pull(
                        "cognito-sub-123"
                ).purchases().size()
        );

        verify(repository).findAll(
                "cognito-sub-123"
        );
    }
}
