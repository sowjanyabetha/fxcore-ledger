package com.fxcore.ledger_transfer_service.repository;

import com.fxcore.ledger_transfer_service.entities.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.UUID;

@Repository
public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, String> {

    @Modifying
    @Query(value = """
            INSERT INTO ledger.idempotency_keys (
                idempotency_key,
                    owner_id,
                        request_hash,
                            expires_at
                )
                    VALUES(
                        :key,
                            :ownerId,
                                :requestHash,
                                    :expiresAt
                        )
                            ON CONFLICT (idempotency_key) DO NOTHING
    """, nativeQuery = true)
    int claimIdempotencyKey(
            @Param("key") String key,
            @Param("ownerId") UUID ownerId,
            @Param("requestHash") String requestHash,
            @Param("expiresAt")OffsetDateTime expiresAt
            );

}
