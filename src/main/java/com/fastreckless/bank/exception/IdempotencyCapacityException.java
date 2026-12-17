package com.fastreckless.bank.exception;

public class IdempotencyCapacityException
        extends RuntimeException {

    public IdempotencyCapacityException() {
        super("Idempotency storage capacity exceeded");
    }
}