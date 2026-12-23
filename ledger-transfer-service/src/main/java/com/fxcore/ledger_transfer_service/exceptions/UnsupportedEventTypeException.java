package com.fxcore.ledger_transfer_service.exceptions;

public class UnsupportedEventTypeException
        extends RuntimeException {

    public UnsupportedEventTypeException(String message) {
        super(message);
    }
}