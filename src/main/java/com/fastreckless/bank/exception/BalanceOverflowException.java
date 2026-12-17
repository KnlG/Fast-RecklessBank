package com.fastreckless.bank.exception;

public class BalanceOverflowException
        extends RuntimeException {

    public BalanceOverflowException() {
        super("Maximum account balance exceeded");
    }
}