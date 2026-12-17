package com.fastreckless.bank.exception;

public class InsufficientFundsException
        extends RuntimeException {

    public InsufficientFundsException() {
        super("Insufficient funds");
    }
}