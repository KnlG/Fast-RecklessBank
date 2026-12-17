package com.fastreckless.bank.util;

public final class MoneyParser {

    private MoneyParser() {
    }

    public static long parsePositiveCents(String value) {

        if (value == null ||
                !value.matches("[1-9][0-9]{0,18}")) {
            throw new IllegalArgumentException(
                    "Amount must be positive integer cents"
            );
        }

        try {
            return Long.parseLong(value);

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Amount exceeds the supported range"
            );
        }
    }
}