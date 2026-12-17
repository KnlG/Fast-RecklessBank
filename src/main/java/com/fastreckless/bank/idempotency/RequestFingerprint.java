package com.fastreckless.bank.idempotency;

import java.util.UUID;

/**
 * The details that must match when retrying a request.
 * For example, changing "Alex" to "alex" counts as a different request.
 */
public record RequestFingerprint(
        OperationType operation,
        UUID accountId,
        UUID recipientId,
        long amount,
        String accountName
) {

    public static RequestFingerprint createAccount(String name) {
        return new RequestFingerprint(
                OperationType.CREATE_ACCOUNT,
                null,
                null,
                0L,
                name
        );
    }

    public static RequestFingerprint deposit(UUID id, long amount) {
        return new RequestFingerprint(
                OperationType.DEPOSIT,
                id,
                null,
                amount,
                null
        );
    }

    public static RequestFingerprint withdraw(UUID id, long amount) {
        return new RequestFingerprint(
                OperationType.WITHDRAW,
                id,
                null,
                amount,
                null
        );
    }

    public static RequestFingerprint transfer(
            UUID from,
            UUID to,
            long amount
    ) {
        return new RequestFingerprint(
                OperationType.TRANSFER,
                from,
                to,
                amount,
                null
        );
    }
}