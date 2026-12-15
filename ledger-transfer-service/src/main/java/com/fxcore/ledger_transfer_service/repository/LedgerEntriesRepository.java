package com.fxcore.ledger_transfer_service.repository;

import com.fxcore.ledger_transfer_service.entities.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface LedgerEntriesRepository extends JpaRepository<LedgerEntry, UUID> {
}
