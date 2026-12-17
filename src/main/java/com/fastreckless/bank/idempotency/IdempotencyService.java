package com.fastreckless.bank.idempotency;

import com.fastreckless.bank.exception.IdempotencyConflictException;
import com.fastreckless.bank.exception.IdempotencyCapacityException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class IdempotencyService {

    private final Object lock = new Object();

    private final Map<UUID, IdempotencyEntry> inProgress =
            new HashMap<>();

    // Keep the oldest results first so cleanup can stop at the first unexpired result.
    private final LinkedHashMap<UUID, IdempotencyEntry> completed =
            new LinkedHashMap<>();

    private final long ttlNanos;
    private final int maxEntries;

    public IdempotencyService(
            @Value("${bank.idempotency.ttl}") Duration ttl,
            @Value("${bank.idempotency.max-entries}") int maxEntries
    ) {
        if (!ttl.isPositive()) {
            throw new IllegalArgumentException("bank.idempotency.ttl must be positive");
        }
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("bank.idempotency.max-entries must be positive");
        }
        this.ttlNanos = ttl.toNanos();
        this.maxEntries = maxEntries;
    }

    /**
     * Runs the request once and saves the result, including any error.
     * A matching retry waits if needed and gets the original result.
     * Once we remove the key, a retry can run the request again.
     *
     * @throws IdempotencyConflictException if another request already uses this key
     * @throws IdempotencyCapacityException if running requests fill every slot
     */
    public <T> T execute(
            UUID key,
            RequestFingerprint fingerprint,
            Class<T> responseType,
            Supplier<T> operation
    ) {
        IdempotencyEntry entry;
        boolean owner;

        synchronized (lock) {
            entry = inProgress.get(key);

            if (entry == null) {
                entry = completed.get(key);
            }

            owner = entry == null;

            if (owner) {
                if (inProgress.size() + completed.size() >= maxEntries) {
                    if (completed.isEmpty()) {
                        throw new IdempotencyCapacityException();
                    }

                    completed.pollFirstEntry();
                }

                entry = new IdempotencyEntry(fingerprint);
                inProgress.put(key, entry);
            }
        }

        // Work outside the lock so requests with other keys can run too.
        if (!owner) {
            return replay(entry, fingerprint, responseType);
        }

        try {
            T result = operation.get();

            entry.result().complete(result);

            return result;

        } catch (RuntimeException | Error exception) {
            entry.result().completeExceptionally(exception);

            throw exception;

        } finally {
            synchronized (lock) {
                entry.markCompleted();

                inProgress.remove(key);
                completed.put(key, entry);
            }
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

    @Scheduled(fixedDelayString = "${bank.idempotency.cleanup-interval}")
    public void removeExpiredEntries() {
        synchronized (lock) {
            long now = System.nanoTime();

            while (!completed.isEmpty()) {
                var oldest = completed.firstEntry().getValue();

                if (now - oldest.completedAtNanos() < ttlNanos) {
                    break;
                }

                completed.pollFirstEntry();
            }
        }
    }
}
