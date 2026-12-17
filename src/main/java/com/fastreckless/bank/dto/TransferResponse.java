package com.fastreckless.bank.dto;

import com.fastreckless.bank.model.Transfer;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID id,
        UUID fromAccountId,
        UUID toAccountId,
        String amount,
        Instant timestamp
) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.id(),
                transfer.fromAccountId(),
                transfer.toAccountId(),
                Long.toString(transfer.amount()),
                transfer.timestamp()
        );
    }
}