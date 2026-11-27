package com.julesmeister.tipid.purchase;

import static com.julesmeister.tipid.purchase.PurchaseSyncModels.*;

import java.time.Clock;

import org.springframework.stereotype.Service;

@Service
class PurchaseSyncService {

    private final DynamoDbPurchaseSyncRepository repository;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    PurchaseSyncService(
            DynamoDbPurchaseSyncRepository repository
    ) {
        this(
                repository,
                Clock.systemUTC()
        );
    }

    PurchaseSyncService(
            DynamoDbPurchaseSyncRepository repository,
            Clock clock
    ) {
        this.repository = repository;
        this.clock = clock;
    }

    PushResult push(
            String subject,
            PurchaseInput input
    ) {
        if (
                subject == null ||
                subject.isBlank()
        ) {
            throw new IllegalArgumentException(
                    "Authenticated subject is required."
            );
        }

        long updatedAt =
                clock.millis();

        repository.putGraph(
                subject,
                input,
                updatedAt
        );

        return new PushResult(
                input.id(),
                updatedAt
        );
    }

    Page pull(
            String subject
    ) {
        if (
                subject == null ||
                subject.isBlank()
        ) {
            throw new IllegalArgumentException(
                    "Authenticated subject is required."
            );
        }

        return new Page(
                repository.findAll(subject)
        );
    }
}
