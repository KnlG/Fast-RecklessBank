package com.fastreckless.bank.dto;

import com.fastreckless.bank.model.Account;

import java.util.UUID;

public record AccountResponse(
        UUID id,
        String name,
        String balance
) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                Long.toString(account.getBalance())
        );
    }
}