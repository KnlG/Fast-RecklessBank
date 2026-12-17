package com.fastreckless.bank.idempotency;

import com.fastreckless.bank.exception.IdempotencyCapacityException;
import com.fastreckless.bank.exception.IdempotencyConflictException;
import com.fastreckless.bank.exception.InsufficientFundsException;
import com.fastreckless.bank.model.Account;
import com.fastreckless.bank.model.Transfer;
import com.fastreckless.bank.repository.AccountRepository;
import com.fastreckless.bank.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

class IdempotencyServiceTest {

    private IdempotencyService service;

    @BeforeEach
    void setUp() {
        service = new IdempotencyService(Duration.ofHours(1), 100);
    }

    @Test
    void shouldEvictOldestCompletedEntryWhenCapacityIsReached() {
        service = new IdempotencyService(Duration.ofHours(1), 2);

        var request = RequestFingerprint.deposit(UUID.randomUUID(), 100);

        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();

        AtomicInteger executions = new AtomicInteger();

        assertEquals(1, service.execute(
                first, request, Integer.class, executions::incrementAndGet));

        assertEquals(2, service.execute(
                second, request, Integer.class, executions::incrementAndGet));

        assertEquals(3, service.execute(
                third, request, Integer.class, executions::incrementAndGet));

        // Second entry is still retained.
        assertEquals(2, service.execute(
                second, request, Integer.class, executions::incrementAndGet));

        // First entry was evicted.
        assertEquals(4, service.execute(
                first, request, Integer.class, executions::incrementAndGet));
    }

    @Test
    void shouldRejectNonPositiveLimits() {
        assertThrows(IllegalArgumentException.class, () -> new IdempotencyService(Duration.ZERO, 1));
        assertThrows(IllegalArgumentException.class, () -> new IdempotencyService(Duration.ofHours(1), 0));
    }

    @Test
    void shouldExecuteSameRequestOnlyOnce() {

        UUID key = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        var fingerprint =
                RequestFingerprint.deposit(accountId, 1000);

        AtomicInteger executions = new AtomicInteger();

        for (int i = 0; i < 10; i++) {

            Integer result = service.execute(
                    key,
                    fingerprint,
                    Integer.class,
                    executions::incrementAndGet
            );

            assertEquals(1, result);
        }

        assertEquals(1, executions.get());
    }

    @Test
    void shouldRejectSameKeyWithDifferentAmount() {

        UUID key = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        service.execute(
                key,
                RequestFingerprint.deposit(accountId, 1000),
                String.class,
                () -> "success"
        );

        assertThrows(
                IdempotencyConflictException.class,
                () -> service.execute(
                        key,
                        RequestFingerprint.deposit(accountId, 2000),
                        String.class,
                        () -> "another result"
                )
        );
    }

    @Test
    void shouldExecuteRequestsWithDifferentKeys() {

        UUID accountId = UUID.randomUUID();

        var fingerprint =
                RequestFingerprint.deposit(accountId, 1000);

        AtomicInteger executions = new AtomicInteger();

        service.execute(
                UUID.randomUUID(),
                fingerprint,
                Integer.class,
                executions::incrementAndGet
        );

        service.execute(
                UUID.randomUUID(),
                fingerprint,
                Integer.class,
                executions::incrementAndGet
        );

        assertEquals(2, executions.get());
    }

    @Test
    void shouldReplayOriginalFailure() {

        UUID key = UUID.randomUUID();

        var fingerprint = RequestFingerprint.withdraw(
                UUID.randomUUID(),
                1000
        );

        AtomicInteger executions = new AtomicInteger();

        for (int i = 0; i < 5; i++) {

            assertThrows(
                    InsufficientFundsException.class,
                    () -> service.execute(
                            key,
                            fingerprint,
                            String.class,
                            () -> {
                                executions.incrementAndGet();

                                throw new InsufficientFundsException();
                            }
                    )
            );
        }

        assertEquals(1, executions.get());
    }

    @Test
    void shouldExecuteConcurrentDuplicatesOnlyOnce()
            throws Exception {

        int threadCount = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch ready =
                new CountDownLatch(threadCount);

        CountDownLatch start =
                new CountDownLatch(1);

        AtomicInteger executions = new AtomicInteger();

        UUID key = UUID.randomUUID();

        var fingerprint = RequestFingerprint.deposit(
                UUID.randomUUID(),
                1000
        );

        List<Future<Integer>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {

                futures.add(executor.submit(() -> {

                    ready.countDown();
                    start.await();

                    return service.execute(
                            key,
                            fingerprint,
                            Integer.class,
                            executions::incrementAndGet
                    );
                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS));

            start.countDown();

            for (Future<Integer> future : futures) {
                assertEquals(
                        1,
                        future.get(5, TimeUnit.SECONDS)
                );
            }

            assertEquals(1, executions.get());

        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldNotTransferMoneyTwice() {

        AccountService bank =
                new AccountService(new AccountRepository());

        Account alice = bank.createAccount("Alice");
        Account bob = bank.createAccount("Bob");

        bank.deposit(alice.getId(), 10000);

        UUID key = UUID.randomUUID();

        var fingerprint = RequestFingerprint.transfer(
                alice.getId(),
                bob.getId(),
                3000
        );

        Transfer first = service.execute(
                key,
                fingerprint,
                Transfer.class,
                () -> bank.transfer(
                        alice.getId(),
                        bob.getId(),
                        3000
                )
        );

        Transfer second = service.execute(
                key,
                fingerprint,
                Transfer.class,
                () -> bank.transfer(
                        alice.getId(),
                        bob.getId(),
                        3000
                )
        );

        assertEquals(first.id(), second.id());

        assertEquals(7000, alice.getBalance());
        assertEquals(3000, bob.getBalance());

        assertEquals(
                1,
                alice.getOutgoingTransfers().size()
        );
    }
}
