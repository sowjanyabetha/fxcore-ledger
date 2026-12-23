package com.fxcore.ledger_transfer_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.kafka.topics")
public record KafkaTopicProperties(
    String riskRequested,
    String riskEvaluated
) {
}
