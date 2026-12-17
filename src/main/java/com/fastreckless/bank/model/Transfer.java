package com.fastreckless.bank.model;

import java.time.Instant;
import java.util.UUID;

public record Transfer(
        UUID id,
        UUID fromAccountId,
        UUID toAccountId,
        long amount,
        Instant timestamp
) {
}