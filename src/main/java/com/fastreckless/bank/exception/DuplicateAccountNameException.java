package com.fastreckless.bank.exception;

public class DuplicateAccountNameException extends IllegalStateException {
    public DuplicateAccountNameException() {
        super("An account with this name already exists");
    }
}
