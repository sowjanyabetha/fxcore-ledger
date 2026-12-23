package com.fxcore.ledger_transfer_service.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class KafkaEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;

    public CompletableFuture<SendResult<String, String>> publish(
            String topic,
            String key,
            String payload,
            Map<String, String> headers
    ) {

        ProducerRecord<String, String> record =
                new ProducerRecord<>(topic, key, payload);
        headers.forEach((headerkey, headerValue) -> {

            if(headerkey != null) {
                record.headers().add(
                        headerkey,
                        headerValue.getBytes(StandardCharsets.UTF_8)
                );
            }
        });

        log.debug(
                "Publishing kafka event: topic={}, key={}",
                topic,
                key
        );

        return kafkaTemplate.send(record);

    }
}
