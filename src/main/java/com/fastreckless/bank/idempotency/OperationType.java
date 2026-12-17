package com.fastreckless.bank.idempotency;

public enum OperationType {
    CREATE_ACCOUNT,
    DEPOSIT,
    WITHDRAW,
    TRANSFER
}