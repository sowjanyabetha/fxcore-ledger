package com.fxcore.ledger_transfer_service.events;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record RiskAssessmentRequestedEvent(
        UUID eventId,
        UUID transferId,
        UUID ownerId,
        UUID fromAccountId,
        UUID toAccountId,
        long SourceAmount,
        String sourceCurrency,
        long targetAmount,
        String targetCurrency,
        BigDecimal fxRate,
        OffsetDateTime occurredAt
) {
}
