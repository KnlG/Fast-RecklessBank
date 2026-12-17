package com.fastreckless.bank.idempotency;

import com.fastreckless.bank.exception.IdempotencyConflictException;
import com.fastreckless.bank.exception.IdempotencyCapacityException;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

@Service
public class IdempotencyService {

    private static final long TTL_NANOS =
            Duration.ofHours(1).toNanos();

    private static final int MAX_ENTRIES = 100_000;

    private final ConcurrentMap<UUID, IdempotencyEntry> entries =
            new ConcurrentHashMap<>();

    private final Semaphore capacity =
            new Semaphore(MAX_ENTRIES);

    /**
     * Runs the operation once while its key is retained. Matching callers
     * share the original result or exception, even if they arrive before
     * the operation finishes. Expiry starts at completion.
     *
     * @throws IdempotencyConflictException if the key identifies another request
     * @throws IdempotencyCapacityException if no slot is available for a new key
     */
    public <T> T execute(
            UUID key,
            RequestFingerprint fingerprint,
            Class<T> responseType,
            Supplier<T> operation
    ) {
        IdempotencyEntry existing = entries.get(key);

        if (existing != null) {
            return replay(existing, fingerprint, responseType);
        }

        if (!capacity.tryAcquire()) {
            // A concurrent caller may have claimed the last slot for this very key.
            existing = entries.get(key);

            if (existing != null) {
                return replay(existing, fingerprint, responseType);
            }

            throw new IdempotencyCapacityException();
        }

        IdempotencyEntry candidate =
                new IdempotencyEntry(fingerprint);

        existing = entries.putIfAbsent(key, candidate);

        if (existing != null) {
            capacity.release();

            return replay(
                    existing,
                    fingerprint,
                    responseType
            );
        }

        try {
            T result = operation.get();

            candidate.result().complete(result);

            return result;

        } catch (RuntimeException | Error exception) {

            candidate.result()
                    .completeExceptionally(exception);

            throw exception;

        } finally {
            candidate.markCompleted();
        }
    }

    private <T> T replay(
            IdempotencyEntry entry,
            RequestFingerprint fingerprint,
            Class<T> responseType
    ) {
        if (!entry.fingerprint().equals(fingerprint)) {
            throw new IdempotencyConflictException();
        }

        try {
            return responseType.cast(entry.result().join());

        } catch (CompletionException exception) {

            Throwable cause = exception.getCause();

            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }

            if (cause instanceof Error error) {
                throw error;
            }

            throw exception;
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public void removeExpiredEntries() {

        long now = System.nanoTime();

        entries.forEach((key, entry) -> {

            long completedAt = entry.completedAtNanos();

            if (completedAt != 0
                    && entry.result().isDone()
                    && now - completedAt >= TTL_NANOS) {

                if (entries.remove(key, entry)) {
                    capacity.release();
                }
            }
        });
    }
}
