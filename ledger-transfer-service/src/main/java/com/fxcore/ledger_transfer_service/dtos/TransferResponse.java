package com.fxcore.ledger_transfer_service.dtos;

import com.fxcore.ledger_transfer_service.Enums.RiskStatus;
import com.fxcore.ledger_transfer_service.Enums.TransferStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID id,
        UUID fromAccountId,
        UUID toAccountId,
        Long sourceAmount,
        String sourceCurrency,
        Long targetAmount,
        String targetCurrency,
        BigDecimal fxRate,
        TransferStatus status,
        RiskStatus riskStatus,
        Instant createdAt,
        Instant updatedAt
) {
}
