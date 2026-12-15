package com.fxcore.ledger_transfer_service.service;

import com.fxcore.ledger_transfer_service.Enums.RiskStatus;
import com.fxcore.ledger_transfer_service.Enums.TransferStatus;
import com.fxcore.ledger_transfer_service.dtos.TransferRequest;
import com.fxcore.ledger_transfer_service.dtos.TransferResponse;
import com.fxcore.ledger_transfer_service.entities.Account;
import com.fxcore.ledger_transfer_service.entities.IdempotencyKey;
import com.fxcore.ledger_transfer_service.entities.Transfer;
import com.fxcore.ledger_transfer_service.exceptions.IdempotencyConflictException;
import com.fxcore.ledger_transfer_service.exceptions.InvalidTransferException;
import com.fxcore.ledger_transfer_service.exceptions.ResourceNotFoundException;
import com.fxcore.ledger_transfer_service.repository.AccountsRepository;
import com.fxcore.ledger_transfer_service.repository.IdempotencyKeyRepository;
import com.fxcore.ledger_transfer_service.repository.TransferRepository;
import com.fxcore.ledger_transfer_service.util.RequestHashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.Currency;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final AccountsRepository accountsRepository;

    private final TransferRepository transferRepository;

    private final IdempotencyKeyRepository idempotencyKeyRepository;

    private final ObjectMapper objectMapper;

    public Account getAccounts(UUID id) {
       return accountsRepository.findById(id)
               .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id ));

    }

    @Transactional
    public TransferResponse initiateTransfer(TransferRequest request, UUID ownerId) {
        validateRequest(request);

        String key = request.idempotencyKey();

        String requestHash = RequestHashUtil.generateHash(request);

        int insertedRows = idempotencyKeyRepository.claimIdempotencyKey(
                key,
                ownerId,
                requestHash,
                OffsetDateTime.now().plusHours(24)
        );

        if(insertedRows == 0) {
            IdempotencyKey existingKey = idempotencyKeyRepository.findById(key)
                    .orElseThrow(() -> new IllegalStateException("Idempotency record not found"));

            return handleExistingRequest(
                    existingKey,
                    ownerId,
                    requestHash
            );
        }

        Transfer transfer = createTransfer(request);
        Transfer savedTransfer = transferRepository.saveAndFlush(transfer);
        TransferResponse response =  new TransferResponse(
                savedTransfer.getId(),
                savedTransfer.getFromAccountId(),
                savedTransfer.getToAccountId(),
                savedTransfer.getSourceAmount(),
                savedTransfer.getSourceCurrency(),
                savedTransfer.getTargetAmount(),
                savedTransfer.getTargetCurrency(),
                savedTransfer.getFxRate(),
                savedTransfer.getStatus(),
                savedTransfer.getRiskStatus(),
                savedTransfer.getCreatedAt().toInstant(),
                savedTransfer.getUpdatedAt().toInstant()
        );

        storeIdempotencyResponse(
          key,
          savedTransfer.getId(),
                response
        );

        return response;
    }

    private Transfer createTransfer(TransferRequest request) {
        Long targetAmount = calculateTargetAmount(request, request.fxRate());
        Transfer transfer = new Transfer();
        transfer.setIdempotencyKey(request.idempotencyKey());
        transfer.setFromAccountId(request.fromAccountId());
        transfer.setToAccountId(request.toAccountId());
        transfer.setSourceAmount(request.sourceAmount());
        transfer.setTargetAmount(targetAmount);
        transfer.setSourceCurrency(request.sourceCurrency());
        transfer.setTargetCurrency(request.targetCurrency());
        transfer.setFxRate(request.fxRate());
        transfer.setStatus(TransferStatus.PENDING);
        transfer.setRiskStatus(RiskStatus.PENDING);
        return transfer;
    }

    private Long calculateTargetAmount(TransferRequest request, BigDecimal fxRate) {
        int sourceFractionDigits = Currency.getInstance(request.sourceCurrency())
                .getDefaultFractionDigits();
        int targetFractionDigits = Currency.getInstance(request.targetCurrency())
                .getDefaultFractionDigits();

        try {

            long targetAmount = BigDecimal
                    .valueOf(request.sourceAmount())
                    .movePointLeft(sourceFractionDigits)
                    .multiply(fxRate)
                    .movePointRight(targetFractionDigits)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

            if (targetAmount <= 0) {
                throw new InvalidTransferException(
                        "Target amount must be greater than zero"
                );
            }

            return targetAmount;

        } catch (ArithmeticException e) {
            throw new InvalidTransferException(
                    "Target amount exceeds supported range"
            );
        }
    }


    private void validateRequest(TransferRequest request){
        if(request.fromAccountId().equals(request.toAccountId())){
            throw new InvalidTransferException("Source and destination accounts must be different");
        }

        validateCurrency(request.sourceCurrency());
        validateCurrency(request.targetCurrency());

        if(request.sourceCurrency().equals(request.targetCurrency())){
            if(request.fxRate() != null && request.fxRate().compareTo(BigDecimal.ONE) != 0){
                throw new InvalidTransferException("FX rate must be 1 for same currency transfers");
            }
        } else{
            if(request.fxRate() == null){
                throw new InvalidTransferException(
                        "FX rate is required for cross currency transfers"
                );
            }
        }

    }


    private void validateCurrency(String currencyCode){
        Currency currency;
        try {
            currency = Currency.getInstance(currencyCode);
        } catch (IllegalArgumentException e) {
            throw new InvalidTransferException("Invalid Currency Code: " + currencyCode);
        }
        if (currency.getDefaultFractionDigits() < 0) {
            throw new InvalidTransferException(
                    "Unsupported Currency: " + currencyCode
            );
        }
    }

    private TransferResponse getStoredResponse(
            IdempotencyKey existingKey) {

        try {
            return objectMapper.readValue(
                    existingKey.getResponseBody(),
                    TransferResponse.class
            );

        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "Unable to deserialize stored transfer response", e
            );
        }

    }

    private TransferResponse handleExistingRequest(IdempotencyKey existingKey,
                                                   UUID ownerId,
                                                   String requestHash){
        if (!existingKey.getOwnerId().equals(ownerId)) {

            throw new IdempotencyConflictException(
                    "Idempotency key is unavailable"
            );
        }
        if (!existingKey.getRequestHash().equals(requestHash)) {

            throw new IdempotencyConflictException(
                    "Idempotency key already used with a different request"
            );
        }
        if (!existingKey.getExpiresAt()
                .isAfter(OffsetDateTime.now())) {

            throw new IdempotencyConflictException(
                    "Idempotency key has expired. Use a new key"
            );
        }
        if (existingKey.getResponseBody() == null ||
                existingKey.getResponseStatus() == null) {

            throw new IdempotencyConflictException(
                    "Transfer response is not yet available"
            );
        }
        return getStoredResponse(existingKey);
    }

    private void storeIdempotencyResponse(String key,
                                          UUID transferId,
                                          TransferResponse response){
        IdempotencyKey idempotencyKey = idempotencyKeyRepository.findById(key)
                .orElseThrow(() -> new IllegalStateException("Idempotency record not found"));

        idempotencyKey.setTransferId(transferId);
        idempotencyKey.setResponseBody(objectMapper.writeValueAsString(response));
        idempotencyKey.setResponseStatus(HttpStatus.ACCEPTED.value());

    }

}
