package com.julesmeister.tipid.purchase;

import static com.julesmeister.tipid.purchase.PurchaseSyncModels.*;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

@Controller
public class PurchaseSyncController {

    private final PurchaseSyncService service;

    PurchaseSyncController(
            PurchaseSyncService service
    ) {
        this.service = service;
    }

    @MutationMapping
    PushResult pushPurchase(
            @AuthenticationPrincipal
            Jwt jwt,
            @Argument
            PurchaseInput input
    ) {
        return service.push(
                jwt.getSubject(),
                input
        );
    }

    @QueryMapping
    Page purchases(
            @AuthenticationPrincipal
            Jwt jwt
    ) {
        return service.pull(
                jwt.getSubject()
        );
    }
}
