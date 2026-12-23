package com.fxcore.ledger_transfer_service.messaging;

import com.fxcore.ledger_transfer_service.Enums.EventType;
import com.fxcore.ledger_transfer_service.config.KafkaTopicProperties;
import com.fxcore.ledger_transfer_service.exceptions.UnsupportedEventTypeException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KafkaTopicResolver {

    private final KafkaTopicProperties properties;

    public String resolveTopic(EventType eventType){
        return switch (eventType) {
            case RISK_ASSESSMENT_REQUESTED ->
                properties.riskRequested();

//            default -> throw new IllegalArgumentException(
//                    "No Kafka topic configured for event type: "
//                            + eventType
//            );
            default -> throw new UnsupportedEventTypeException(
                    "No Kafka topic configured for event type: "
                            + eventType
            );

        };
    }
}
