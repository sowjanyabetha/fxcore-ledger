package com.fxcore.ledger_transfer_service.exceptions;

public class AccountAccessDeniedException extends RuntimeException{

    public AccountAccessDeniedException(String message) {
        super(message);
    }
}
