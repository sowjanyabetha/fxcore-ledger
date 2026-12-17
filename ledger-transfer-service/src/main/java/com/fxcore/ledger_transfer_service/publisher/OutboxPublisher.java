package com.fxcore.ledger_transfer_service.publisher;

import com.fxcore.ledger_transfer_service.Enums.OutboxStatus;
import com.fxcore.ledger_transfer_service.config.OutboxPublisherProperties;
import com.fxcore.ledger_transfer_service.entities.OutboxEvent;
import com.fxcore.ledger_transfer_service.repository.OutboxEventsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxEventsRepository outboxEventsRepository;
    private final OutboxPublisherProperties properties;

    @Scheduled(fixedDelayString = "${outbox.publisher.fixed-delay-ms}")
    @Transactional
    public void publishPendingEvents() {

        List<OutboxEvent> events = outboxEventsRepository
                .findEventsForPublishing(
                        OutboxStatus.PENDING.name(),
                        properties.batchSize()
                );
        if(events.isEmpty()) {
            return;
        }

        log.info("Found {} pending outbox events", events.size());

        for(OutboxEvent event : events) {
            log.info(
                    "Processing outbox event: eventId={}," +
                    "eventType={}, aggregateId={}, correlationId={}",
                    event.getId(),
                    event.getEventType(),
                    event.getAggregateId(),
                    event.getCorrelationId()
            );
        }

    }


}
