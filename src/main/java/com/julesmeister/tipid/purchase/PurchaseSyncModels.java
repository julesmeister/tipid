package com.julesmeister.tipid.purchase;

import java.util.List;

final class PurchaseSyncModels {

    private PurchaseSyncModels() {
    }

    record PurchaseInput(
            String id,
            String storeName,
            double purchasedAtEpochDay,
            String currency,
            Double declaredTotal,
            String source,
            double createdAtEpochMillis,
            List<PurchaseItemInput> items,
            List<PriceObservationInput> observations
    ) {
    }

    record PurchaseItemInput(
            String id,
            String purchaseId,
            String pantryItemId,
            String name,
            String normalizedName,
            double quantity,
            String unit,
            String category,
            Double linePrice,
            Double estimatedShelfLifeDays,
            Double estimatedExpiryEpochDay
    ) {
    }

    record PriceObservationInput(
            String id,
            String purchaseId,
            String purchaseItemId,
            String normalizedName,
            String displayName,
            String storeName,
            String currency,
            double packQuantity,
            String unit,
            double packPrice,
            double unitPrice,
            double observedAtEpochDay,
            double createdAtEpochMillis
    ) {
    }

    record PurchaseRecord(
            String id,
            String storeName,
            double purchasedAtEpochDay,
            String currency,
            Double declaredTotal,
            String source,
            double createdAtEpochMillis,
            List<PurchaseItemRecord> items,
            List<PriceObservationRecord> observations
    ) {
    }

    record PurchaseItemRecord(
            String id,
            String purchaseId,
            String pantryItemId,
            String name,
            String normalizedName,
            double quantity,
            String unit,
            String category,
            Double linePrice,
            Double estimatedShelfLifeDays,
            Double estimatedExpiryEpochDay
    ) {
    }

    record PriceObservationRecord(
            String id,
            String purchaseId,
            String purchaseItemId,
            String normalizedName,
            String displayName,
            String storeName,
            String currency,
            double packQuantity,
            String unit,
            double packPrice,
            double unitPrice,
            double observedAtEpochDay,
            double createdAtEpochMillis
    ) {
    }

    record PushResult(
            String purchaseId,
            double updatedAtEpochMillis
    ) {
    }

    record Page(
            List<PurchaseRecord> purchases
    ) {
    }
}
