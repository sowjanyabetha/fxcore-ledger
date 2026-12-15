package com.fxcore.ledger_transfer_service.exceptions;

public class IdempotencyConflictException extends RuntimeException{

    public IdempotencyConflictException(String message){
        super(message);
    }
}
