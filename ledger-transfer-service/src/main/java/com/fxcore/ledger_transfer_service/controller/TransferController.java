package com.fxcore.ledger_transfer_service.controller;

import com.fxcore.ledger_transfer_service.dtos.AccountResponse;
import com.fxcore.ledger_transfer_service.dtos.TransferRequest;
import com.fxcore.ledger_transfer_service.dtos.TransferResponse;
import com.fxcore.ledger_transfer_service.entities.Account;
import com.fxcore.ledger_transfer_service.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class TransferController {
    private final TransferService transferService;

    @PostMapping("/transfer")
    public ResponseEntity<TransferResponse> createTransfer(@RequestBody TransferRequest request) {
        UUID ownerId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        TransferResponse response = transferService.initiateTransfer(request, ownerId);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/accounts/{id}")
    public ResponseEntity<AccountResponse> getAccounts(@PathVariable UUID id) {
        Account account = transferService.getAccounts(id);
        AccountResponse response = new AccountResponse(
                account.getId(),
                account.getOwnerId(),
                account.getHolderName(),
                account.getCurrency(),
                account.getAvailableBalance(),
                account.getReservedBalance(),
                account.getStatus().name(),
                account.getCreatedAt()

        );
        return ResponseEntity.ok(response);
    }
}
