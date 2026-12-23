package com.fxcore.ledger_transfer_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "outbox.publisher")
public record OutboxPublisherProperties(
        int batchSize,
        long ackTimeoutMs,
        int maxAttempts,
        long initialRetryDelayMs,
        long maxRetryDelayMs
) {
}
