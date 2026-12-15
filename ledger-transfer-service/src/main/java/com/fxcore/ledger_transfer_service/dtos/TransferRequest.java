package com.fxcore.ledger_transfer_service.dtos;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record TransferRequest(
    @NotBlank(message = "idempotency key is required")
    @Size(max = 120, message = "Idempotency key must be at most 120 characters")
    String idempotencyKey,

    @NotNull(message = "Source account ID is required")
    UUID fromAccountId,

    @NotNull(message = "Destination account ID is required")
    UUID toAccountId,

    @NotNull(message = "Source amount is required")
    @Positive(message = "Source amount must be greater than zero")
    Long sourceAmount,

    @NotBlank(message = "Source currency is required")
    @Pattern(regexp = "^[A-Z]{3}$", message = "Source currency must be a 3-letter uppercase ISO code")
    String sourceCurrency,

    @NotBlank(message = "Target currency is required")
    @Pattern(regexp = "^[A-Z]{3}$", message = "Target currency must be a 3-letter uppercase ISO code")
    String targetCurrency,

    @DecimalMin(value = "0.00000001", inclusive = true, message = "FX rate must be positive")
    @Digits(integer = 11, fraction = 8, message = "FX rate precision exceeds NUMERIC(19,8)")
    BigDecimal fxRate
) {
}
