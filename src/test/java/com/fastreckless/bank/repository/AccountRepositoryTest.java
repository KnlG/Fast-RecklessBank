package com.fastreckless.bank.repository;

import com.fastreckless.bank.exception.DuplicateAccountNameException;
import com.fastreckless.bank.model.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.List;

class AccountRepositoryTest {

    private AccountRepository repository;

    @BeforeEach
    void setUp() {
        repository = new AccountRepository();
    }

    @Test
    void shouldSaveAndRetrieveAccount() {
        Account account = new Account("Alice");

        repository.save(account);

        Account result = repository
                .findById(account.getId())
                .orElseThrow();

        assertSame(account, result);
    }

    @Test
    void shouldReturnEmptyForUnknownAccount() {
        assertTrue(
                repository.findById(UUID.randomUUID()).isEmpty()
        );
    }

    @Test
    void shouldReturnAllAccounts() {
        repository.save(new Account("Alice"));
        repository.save(new Account("Bob"));

        assertEquals(2, repository.findAll().size());
    }

    @Test
    void shouldRejectDuplicateAccount() {
        Account account = new Account("Alice");

        repository.save(account);

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(account)
        );

        assertEquals(1, repository.findAll().size());
    }

    @Test
    void shouldNotAllowModificationOfAccountList() {
        repository.save(new Account("Alice"));

        assertThrows(
                UnsupportedOperationException.class,
                () -> repository.findAll().clear()
        );

        assertEquals(1, repository.findAll().size());
    }

    @Test
    void onlyOneConcurrentSaveCanClaimAName() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    try {
                        repository.save(new Account("Alice"));
                        return true;
                    } catch (DuplicateAccountNameException e) {
                        return false;
                    }
                }));
            }
            start.countDown();
            int successes = 0;
            for (var result : results) {
                if (result.get(10, TimeUnit.SECONDS)) {
                    successes++;
                }
            }
            assertEquals(1, successes);
            assertEquals(1, repository.findAll().size());
        }
    }

    @Test
    void shouldSupportConcurrentAccountCreation() throws Exception {

        int threadCount = 8;
        int accountsPerThread = 1000;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                int worker = i;
                futures.add(executor.submit(() -> {
                    start.await();

                    for (int j = 0; j < accountsPerThread; j++) {
                        repository.save(new Account("Customer " + worker + "-" + j));
                    }

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }

            assertEquals(
                    threadCount * accountsPerThread,
                    repository.findAll().size()
            );

        } finally {
            executor.shutdownNow();
        }
    }
}