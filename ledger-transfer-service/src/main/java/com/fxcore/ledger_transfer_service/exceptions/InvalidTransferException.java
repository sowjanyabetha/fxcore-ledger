package com.fxcore.ledger_transfer_service.exceptions;

public class InvalidTransferException extends RuntimeException{
    public InvalidTransferException(String message) {
        super(message);
    }
}
