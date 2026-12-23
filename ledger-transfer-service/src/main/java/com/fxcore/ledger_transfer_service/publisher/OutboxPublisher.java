package com.fxcore.ledger_transfer_service.publisher;

import com.fxcore.ledger_transfer_service.Enums.OutboxStatus;
import com.fxcore.ledger_transfer_service.config.OutboxPublisherProperties;
import com.fxcore.ledger_transfer_service.entities.OutboxEvent;
import com.fxcore.ledger_transfer_service.exceptions.UnsupportedEventTypeException;
import com.fxcore.ledger_transfer_service.messaging.KafkaEventProducer;
import com.fxcore.ledger_transfer_service.messaging.KafkaTopicResolver;
import com.fxcore.ledger_transfer_service.repository.OutboxEventsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxEventsRepository outboxEventsRepository;
    private final OutboxPublisherProperties properties;
    private final KafkaEventProducer kafkaEventProducer;
    private final KafkaTopicResolver kafkaTopicResolver;

    @Scheduled(fixedDelayString = "${outbox.publisher.fixed-delay-ms}")
    @Transactional
    public void publishPendingEvents() {

        List<OutboxEvent> events = outboxEventsRepository
                .findEventsForPublishing(
                        OutboxStatus.PENDING.name(),
                        properties.batchSize()
                );
        if (events.isEmpty()) {
            return;
        }

        log.info("Found {} pending outbox events", events.size());

        for (OutboxEvent event : events) {

            try {
                publishEvent(event);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();

                log.warn(
                        "Outbox publishing interrupted: eventId={}",
                        event.getId(),
                        ex
                );
                break;
            }
            catch (UnsupportedEventTypeException ex) {

                event.setStatus(OutboxStatus.FAILED);

                event.setLastError(ex.getMessage());

                log.error(
                        "Unsupported outbox event: eventId={}",
                        event.getId(),
                        ex
                );
            } catch (ExecutionException | TimeoutException | RuntimeException ex) {
                log.error(
                        "Failed to publish outbox event: eventId={}",
                        event.getId(),
                        ex
                );
                break;

            }
//            log.info(
//                    "Processing outbox event: eventId={}," +
//                    "eventType={}, aggregateId={}, correlationId={}",
//                    event.getId(),
//                    event.getEventType(),
//                    event.getAggregateId(),
//                    event.getCorrelationId()
//            );
        }

    }


    private void publishEvent(OutboxEvent event)
        throws ExecutionException,
            InterruptedException,
            TimeoutException{

        String topic = kafkaTopicResolver.resolveTopic(
                event.getEventType()
        );

        String key = event.getAggregateId().toString();
        Map<String, String> headers = buildHeaders(event);

        SendResult<String, String> result =
                kafkaEventProducer.publish(
                        topic,
                        key,
                        event.getPayload(),
                        headers
                ).get(
                        properties.ackTimeoutMs(),
                        TimeUnit.MILLISECONDS
                );
        event.setStatus(OutboxStatus.PUBLISHED);
        event.setPublishedAt(OffsetDateTime.now());
        event.setLastError(null);

        log.info(
                "Outbox event acknowledged: eventId={}, " +
                        "topic={}, partition={}, offset={}",
                event.getId(),
                result.getRecordMetadata().topic(),
                result.getRecordMetadata().partition(),
                result.getRecordMetadata().offset()

        );
    }

    private Map<String, String> buildHeaders(OutboxEvent event) {
        Map<String, String> headers = new HashMap<>();
        headers.put("event-id", event.getId().toString());
        headers.put("event-type", event.getEventType().name());
        headers.put(
                "aggregate-type",
                event.getAggregateType().name()
        );

        headers.put("correlation-id", event.getCorrelationId());
        return headers;
    }

    private long calculateRetryDelay(int retryCount) {
        long delay = properties.initialRetryDelayMs();

        long maxDelay = properties.maxRetryDelayMs();

        for(int i  = 1; i < retryCount; i++) {
            if(delay >= maxDelay / 2) {
                return maxDelay;
            }
            delay *= 2;
        }
        return Math.min(delay, maxDelay);
    }

    private void handlePublishingFailure(
            OutboxEvent event,
            Throwable exception
    ) {

        int retryCount = event.getRetryCount() + 1;

        event.setRetryCount(retryCount);

        Throwable cause = exception.getCause() != null
                ? exception.getCause()
                : exception;

        event.setLastError(
                cause.getClass().getSimpleName()
        );

        if (retryCount >= properties.maxAttempts()) {

            event.setStatus(OutboxStatus.FAILED);

            log.error(
                    "Outbox event reached maximum publishing attempts: " +
                            "eventId={}, retryCount={}",
                    event.getId(),
                    retryCount,
                    exception
            );

            return;
        }

        long retryDelayMs = calculateRetryDelay(retryCount);

        OffsetDateTime nextRetryAt = OffsetDateTime.now()
                .plus(
                        retryDelayMs,
                        ChronoUnit.MILLIS
                );

        event.setStatus(OutboxStatus.PENDING);

        event.setNextRetryAt(nextRetryAt);

        log.warn(
                "Outbox event scheduled for retry: " +
                        "eventId={}, retryCount={}, " +
                        "retryDelayMs={}, nextRetryAt={}",
                event.getId(),
                retryCount,
                retryDelayMs,
                nextRetryAt,
                exception
        );
    }
}
