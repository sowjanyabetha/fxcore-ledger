package com.fxcore.ledger_transfer_service.repository;

import com.fxcore.ledger_transfer_service.entities.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxEventsRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query(
            value = """
            SELECT * FROM ledger.outbox_events
                        WHERE status = :status
                          AND next_retry_at <= NOW()
                          ORDER BY created_at ASC, id ASC
                          LIMIT :batchSize
                          FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> findEventsForPublishing(
      @Param("status") String status,
      @Param("batchSize") int batchSize
    );
}
