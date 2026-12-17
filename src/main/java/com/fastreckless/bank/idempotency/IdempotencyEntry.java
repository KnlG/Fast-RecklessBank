package com.fastreckless.bank.idempotency;

import java.util.concurrent.CompletableFuture;

final class IdempotencyEntry {

    private final RequestFingerprint fingerprint;

    private final CompletableFuture<Object> result =
            new CompletableFuture<>();

    private volatile long completedAtNanos;

    IdempotencyEntry(RequestFingerprint fingerprint) {
        this.fingerprint = fingerprint;
    }

    RequestFingerprint fingerprint() {
        return fingerprint;
    }

    CompletableFuture<Object> result() {
        return result;
    }

    long completedAtNanos() {
        return completedAtNanos;
    }

    void markCompleted() {
        completedAtNanos = System.nanoTime();
    }
}