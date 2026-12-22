package com.fxcore.ledger_transfer_service.service;

import com.fxcore.ledger_transfer_service.Enums.*;
import com.fxcore.ledger_transfer_service.dtos.TransferRequest;
import com.fxcore.ledger_transfer_service.dtos.TransferResponse;
import com.fxcore.ledger_transfer_service.entities.Account;
import com.fxcore.ledger_transfer_service.entities.IdempotencyKey;
import com.fxcore.ledger_transfer_service.entities.Transfer;
import com.fxcore.ledger_transfer_service.events.RiskAssessmentRequestedEvent;
import com.fxcore.ledger_transfer_service.exceptions.AccountAccessDeniedException;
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

    private final OutboxService outboxService;

    public Account getAccounts(UUID id) {
       return accountsRepository.findById(id)
               .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id ));

    }

    @Transactional
    public TransferResponse initiateTransfer(TransferRequest request, UUID ownerId) {

        validateRequest(request);

        if (ownerId == null) {
            throw new AccountAccessDeniedException(
                    "Account owner identity is required");
        }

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

        UUID fromAccountId = request.fromAccountId();
        UUID toAccountId = request.toAccountId();

        boolean sourceFirst = fromAccountId.compareTo(toAccountId) < 0;

        UUID firstAccountId = sourceFirst
                ? fromAccountId
                : toAccountId;

        UUID secondAccountId = sourceFirst
                ? toAccountId
                : fromAccountId;

        Account firstAccount = accountsRepository
                .findByIdForUpdate(firstAccountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found: " + firstAccountId));

        Account secondAccount = accountsRepository
                .findByIdForUpdate(secondAccountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found: " + secondAccountId));

       Account sourceAccount = sourceFirst
               ? firstAccount
               : secondAccount;

        Account targetAccount = sourceFirst
                ? secondAccount
                : firstAccount;

        validateSourceAccount(sourceAccount, request, ownerId);

        validateTargetAccount(targetAccount, request);

        validateAvailableBalance(sourceAccount, request.sourceAmount());

        Transfer transfer = createTransfer(request);

        reserveFunds(sourceAccount, request.sourceAmount());

        Transfer savedTransfer = transferRepository.saveAndFlush(transfer);

        UUID eventId = UUID.randomUUID();

        String correlationId = savedTransfer.getId().toString();

        RiskAssessmentRequestedEvent riskEvent =
                new RiskAssessmentRequestedEvent(
                        eventId,
                        savedTransfer.getId(),
                        ownerId,
                        savedTransfer.getFromAccountId(),
                        savedTransfer.getToAccountId(),
                        savedTransfer.getSourceAmount(),
                        savedTransfer.getSourceCurrency(),
                        savedTransfer.getTargetAmount(),
                        savedTransfer.getTargetCurrency(),
                        savedTransfer.getFxRate(),
                        OffsetDateTime.now()
        );

        outboxService.saveEvent(
                eventId,
                AggregateType.TRANSFER,
                savedTransfer.getId(),
                EventType.RISK_ASSESSMENT_REQUESTED,
                riskEvent,
                correlationId);


        TransferResponse response =  buildTransferResponse(savedTransfer);

        storeIdempotencyResponse(
          key,
          savedTransfer.getId(),
                response
        );

        return response;
    }

    private void reserveFunds(Account sourceAccount, Long sourceAmount) {

        long newAvailableBalance =
                sourceAccount.getAvailableBalance() - sourceAmount;

        long newReservedBalance =
                Math.addExact(
                        sourceAccount.getReservedBalance(),
                        sourceAmount
                );

        sourceAccount.setAvailableBalance(newAvailableBalance);
        sourceAccount.setReservedBalance(newReservedBalance);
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

        if (request == null) {
            throw new InvalidTransferException(
                    "Transfer request is required");
        }

        if (request.idempotencyKey() == null ||
                request.idempotencyKey().isBlank() ||
                request.idempotencyKey().length() > 120) {

            throw new InvalidTransferException(
                    "A valid idempotency key is required");
        }

        if (request.fromAccountId() == null ||
                request.toAccountId() == null) {

            throw new InvalidTransferException(
                    "Source and target account IDs are required");
        }

        if(request.fromAccountId().equals(request.toAccountId())){
            throw new InvalidTransferException("Source and destination accounts must be different");
        }

        if (request.sourceAmount() == null ||
                request.sourceAmount() <= 0) {

            throw new InvalidTransferException(
                    "Source amount must be greater than zero");
        }

        validateCurrency(request.sourceCurrency());
        validateCurrency(request.targetCurrency());

        if (request.fxRate() == null ||
                request.fxRate().compareTo(BigDecimal.ZERO) <= 0) {

            throw new InvalidTransferException(
                    "FX rate must be greater than zero");
        }

        BigDecimal fxRate = request.fxRate().stripTrailingZeros();

        if (fxRate.scale() > 8 ||
                fxRate.precision() - fxRate.scale() > 11) {

            throw new InvalidTransferException(
                    "FX rate exceeds supported precision");
        }

        if (request.sourceCurrency().equals(request.targetCurrency())
                && request.fxRate().compareTo(BigDecimal.ONE) != 0) {

            throw new InvalidTransferException(
                    "FX rate must be 1 for same currency transfers");
        }

    }

    private void validateSourceAccount(
            Account sourceAccount,
            TransferRequest request,
            UUID ownerId) {

        if (!sourceAccount.getOwnerId().equals(ownerId)) {
            throw new AccountAccessDeniedException(
                    "You are not authorised to transfer funds from this account");
        }

        if (sourceAccount.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException(
                    "Source account must be active");
        }

        if (!sourceAccount.getCurrency().equals(request.sourceCurrency())) {
            throw new InvalidTransferException(
                    "Source account currency does not match request currency");
        }
    }

    private void validateTargetAccount(
            Account targetAccount,
            TransferRequest request) {

        if (targetAccount.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException(
                    "Target account must be active");
        }

        if (!targetAccount.getCurrency().equals(request.targetCurrency())) {
            throw new InvalidTransferException(
                    "Target account currency does not match request currency");
        }
    }

    private void validateAvailableBalance(
            Account sourceAccount,
            Long sourceAmount) {

        if (sourceAccount.getAvailableBalance() < sourceAmount) {
            throw new InvalidTransferException(
                    "Insufficient available balance");
        }
    }

    private void validateCurrency(String currencyCode){

        if (currencyCode == null || currencyCode.isBlank()) {
            throw new InvalidTransferException(
                    "Currency code is required");
        }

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


    private TransferResponse buildTransferResponse(Transfer transfer) {

        return new TransferResponse(
                transfer.getId(),
                transfer.getFromAccountId(),
                transfer.getToAccountId(),
                transfer.getSourceAmount(),
                transfer.getSourceCurrency(),
                transfer.getTargetAmount(),
                transfer.getTargetCurrency(),
                transfer.getFxRate(),
                transfer.getStatus(),
                transfer.getRiskStatus(),
                transfer.getCreatedAt().toInstant(),
                transfer.getUpdatedAt().toInstant()
        );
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
