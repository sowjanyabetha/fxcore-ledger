package com.fxcore.ledger_transfer_service.dtos;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID ownerId,
        String holderName,
        String currency,
        Long availableBalance,
        Long reservedBalance,
        String status,
        OffsetDateTime createdAt
) {
}
