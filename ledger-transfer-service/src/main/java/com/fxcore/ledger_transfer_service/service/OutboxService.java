package com.fxcore.ledger_transfer_service.service;

import com.fxcore.ledger_transfer_service.Enums.AggregateType;
import com.fxcore.ledger_transfer_service.Enums.EventType;
import com.fxcore.ledger_transfer_service.Enums.OutboxStatus;
import com.fxcore.ledger_transfer_service.entities.OutboxEvent;
import com.fxcore.ledger_transfer_service.repository.OutboxEventsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventsRepository outboxEventsRepository;

    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void saveEvent(
            UUID eventId,
            AggregateType aggregateType,
            UUID aggregateId,
            EventType eventType,
            Object payload,
            String correlationId) {

        try {
            String jsonPayload =
                    objectMapper.writeValueAsString(payload);

            OutboxEvent outboxEvent = new OutboxEvent();

            outboxEvent.setId(eventId);
            outboxEvent.setAggregateId(aggregateId);
            outboxEvent.setAggregateType(aggregateType);
            outboxEvent.setEventType(eventType);
            outboxEvent.setPayload(jsonPayload);
            outboxEvent.setCorrelationId(correlationId);
            outboxEvent.setStatus(OutboxStatus.PENDING);
            outboxEvent.setRetryCount(0);

            outboxEventsRepository.save(outboxEvent);
        } catch (JacksonException ex) {
            throw new IllegalStateException(
                    "Failed to serialize outbox event: " + eventId,
                    ex
            );
        }

    }
}
