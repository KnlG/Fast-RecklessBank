package com.fastreckless.bank.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import com.fastreckless.bank.exception.BalanceOverflowException;
import com.fastreckless.bank.exception.InsufficientFundsException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import com.fastreckless.bank.exception.BalanceOverflowException;
import com.fastreckless.bank.exception.InsufficientFundsException;
import java.util.HashSet;

class AccountTest {

    @Test
    void newAccountShouldHaveZeroBalance() {
        Account account = new Account("Alice");

        assertEquals(0L, account.getBalance());
        assertEquals("Alice", account.getName());
        assertNotNull(account.getId());
    }

    @Test
    void accountsShouldHaveDifferentIds() {
        Account first = new Account("Alice");
        Account second = new Account("Bob");

        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void shouldRejectEmptyAccountName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Account("")
        );
    }

    @Test
    void shouldDepositMoney() {
        Account account = new Account("Alice");

        account.deposit(10000L);

        assertEquals(10000L, account.getBalance());
    }

    @Test
    void shouldWithdrawMoney() {
        Account account = new Account("Alice");

        account.deposit(10000L);
        account.withdraw(3000L);

        assertEquals(7000L, account.getBalance());
    }

    @Test
    void shouldAllowWithdrawingEntireBalance() {
        Account account = new Account("Alice");

        account.deposit(10000L);
        account.withdraw(10000L);

        assertEquals(0L, account.getBalance());
    }

    @Test
    void shouldRejectInsufficientFunds() {
        Account account = new Account("Alice");

        account.deposit(5000L);

        assertThrows(
                InsufficientFundsException.class,
                () -> account.withdraw(10000L)
        );

        assertEquals(5000L, account.getBalance());
    }

    @Test
    void shouldRejectInvalidAmounts() {
        Account account = new Account("Alice");

        assertThrows(
                IllegalArgumentException.class,
                () -> account.deposit(-100L)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> account.withdraw(-100L)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> account.deposit(0L)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> account.withdraw(0L)
        );

        assertEquals(0L, account.getBalance());
    }

    @Test
    void shouldPreventBalanceOverflow() {
        Account account = new Account("Alice");

        account.deposit(Long.MAX_VALUE);

        assertThrows(
                BalanceOverflowException.class,
                () -> account.deposit(1L)
        );

        assertEquals(Long.MAX_VALUE, account.getBalance());
    }

    @Test
    void shouldSupportConcurrentDeposits() throws Exception {

        Account account = new Account("Alice");

        int threadCount = 10;
        int depositsPerThread = 1000;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {

                futures.add(executor.submit(() -> {
                    start.await();

                    for (int j = 0; j < depositsPerThread; j++) {
                        account.deposit(100L);
                    }

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }

            assertEquals(
                    1_000_000L,
                    account.getBalance()
            );

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldPreventConcurrentOverdraft() throws Exception {

        Account account = new Account("Alice");
        account.deposit(10000L);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> withdrawal = () -> {
            start.await();

            try {
                account.withdraw(8000L);
                return true;
            } catch (InsufficientFundsException e) {
                return false;
            }
        };

        try {
            Future<Boolean> first =
                    executor.submit(withdrawal);

            Future<Boolean> second =
                    executor.submit(withdrawal);

            start.countDown();

            boolean firstSucceeded =
                    first.get(5, TimeUnit.SECONDS);

            boolean secondSucceeded =
                    second.get(5, TimeUnit.SECONDS);

            assertNotEquals(
                    firstSucceeded,
                    secondSucceeded
            );

            assertEquals(2000L, account.getBalance());

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldTransferMoney() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(10000L);
        bob.deposit(5000L);

        Transfer transfer = alice.transferTo(bob, 3000L);

        assertEquals(7000L, alice.getBalance());
        assertEquals(8000L, bob.getBalance());

        assertEquals(
                alice.getId(),
                transfer.fromAccountId()
        );

        assertEquals(
                bob.getId(),
                transfer.toAccountId()
        );

        assertEquals(3000L, transfer.amount());
        assertNotNull(transfer.id());
        assertNotNull(transfer.timestamp());
    }

    @Test
    void shouldRejectTransferWithInsufficientFunds() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(1000L);
        bob.deposit(500L);

        assertThrows(
                InsufficientFundsException.class,
                () -> alice.transferTo(bob, 2000L)
        );

        assertEquals(1000L, alice.getBalance());
        assertEquals(500L, bob.getBalance());
    }

    @Test
    void shouldNotWithdrawIfRecipientWouldOverflow() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(1000L);
        bob.deposit(Long.MAX_VALUE);

        assertThrows(
                BalanceOverflowException.class,
                () -> alice.transferTo(bob, 100L)
        );

        assertEquals(1000L, alice.getBalance());
        assertEquals(Long.MAX_VALUE, bob.getBalance());
    }

    @Test
    void shouldRejectSelfTransfer() {
        Account alice = new Account("Alice");

        alice.deposit(1000L);

        assertThrows(
                IllegalArgumentException.class,
                () -> alice.transferTo(alice, 500L)
        );

        assertEquals(1000L, alice.getBalance());
    }

    @Test
    void shouldRejectInvalidTransferAmounts() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(1000L);

        assertThrows(
                IllegalArgumentException.class,
                () -> alice.transferTo(bob, -100L)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> alice.transferTo(bob, 0L)
        );

        assertEquals(1000L, alice.getBalance());
        assertEquals(0L, bob.getBalance());
    }

    @Test
    void shouldSupportConcurrentTransfers() throws Exception {

        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        long initialBalance = 1_000_000L;

        alice.deposit(initialBalance);
        bob.deposit(initialBalance);

        int threadCount = 8;
        int transfersPerThread = 1000;

        ExecutorService executor =
                Executors.newFixedThreadPool(
                        threadCount,
                        task -> {
                            Thread thread = new Thread(task);
                            thread.setDaemon(true);
                            return thread;
                        }
                );

        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {

                boolean aliceToBob = i % 2 == 0;

                futures.add(executor.submit(() -> {
                    start.await();

                    for (int j = 0; j < transfersPerThread; j++) {
                        if (aliceToBob) {
                            alice.transferTo(bob, 100L);
                        } else {
                            bob.transferTo(alice, 100L);
                        }
                    }

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }

            assertEquals(
                    initialBalance,
                    alice.getBalance()
            );

            assertEquals(
                    initialBalance,
                    bob.getBalance()
            );

            assertEquals(
                    initialBalance * 2,
                    alice.getBalance() + bob.getBalance()
            );

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldPreventConcurrentTransferOverdraft()
            throws Exception {

        Account alice = new Account("Alice");
        Account bob = new Account("Bob");
        Account charlie = new Account("Charlie");

        alice.deposit(10000L);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> first = executor.submit(() -> {
                start.await();

                try {
                    alice.transferTo(bob, 8000L);
                    return true;
                } catch (InsufficientFundsException e) {
                    return false;
                }
            });

            Future<Boolean> second = executor.submit(() -> {
                start.await();

                try {
                    alice.transferTo(charlie, 8000L);
                    return true;
                } catch (InsufficientFundsException e) {
                    return false;
                }
            });

            start.countDown();

            assertNotEquals(
                    first.get(5, TimeUnit.SECONDS),
                    second.get(5, TimeUnit.SECONDS)
            );

            assertEquals(2000L, alice.getBalance());

            assertEquals(
                    8000L,
                    bob.getBalance() + charlie.getBalance()
            );

            assertEquals(
                    10000L,
                    alice.getBalance()
                            + bob.getBalance()
                            + charlie.getBalance()
            );

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldRecordOnlyOutgoingTransfers() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(10000L);

        Transfer transfer = alice.transferTo(bob, 3000L);

        assertEquals(
                List.of(transfer),
                alice.getOutgoingTransfers()
        );

        assertTrue(
                bob.getOutgoingTransfers().isEmpty()
        );
    }

    @Test
    void shouldRetainOnlyLast50OutgoingTransfers() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(10000L);

        for (int i = 1; i <= 60; i++) {
            alice.transferTo(bob, i);
        }

        List<Transfer> history =
                alice.getOutgoingTransfers();

        assertEquals(50, history.size());

        assertEquals(60L, history.get(0).amount());

        assertEquals(11L, history.get(49).amount());

        for (int i = 0; i < 50; i++) {
            assertEquals(
                    60L - i,
                    history.get(i).amount()
            );
        }
    }

    @Test
    void shouldNotRecordFailedTransfers() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(1000L);

        Transfer successful = alice.transferTo(bob, 500L);

        assertThrows(
                InsufficientFundsException.class,
                () -> alice.transferTo(bob, 2000L)
        );

        assertEquals(
                List.of(successful),
                alice.getOutgoingTransfers()
        );

        assertEquals(500L, alice.getBalance());
        assertEquals(500L, bob.getBalance());
    }

    @Test
    void shouldNotRecordDepositsOrWithdrawals() {
        Account alice = new Account("Alice");

        alice.deposit(10000L);
        alice.withdraw(2000L);

        assertTrue(
                alice.getOutgoingTransfers().isEmpty()
        );
    }

    @Test
    void shouldNotRecordTransferWhenRecipientOverflows() {
        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(1000L);
        bob.deposit(Long.MAX_VALUE);

        assertThrows(
                BalanceOverflowException.class,
                () -> alice.transferTo(bob, 100L)
        );

        assertTrue(
                alice.getOutgoingTransfers().isEmpty()
        );

        assertEquals(1000L, alice.getBalance());
        assertEquals(Long.MAX_VALUE, bob.getBalance());
    }

    @Test
    void shouldMaintainHistoryDuringConcurrentTransfers()
            throws Exception {

        Account alice = new Account("Alice");
        Account bob = new Account("Bob");

        alice.deposit(10000L);

        int threadCount = 10;
        int transfersPerThread = 5;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<List<Transfer>>> futures =
                new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                futures.add(executor.submit(() -> {

                    start.await();

                    List<Transfer> completed =
                            new ArrayList<>();

                    for (int j = 0; j < transfersPerThread; j++) {
                        completed.add(
                                alice.transferTo(bob, 100L)
                        );
                    }

                    return completed;
                }));
            }

            start.countDown();

            List<Transfer> completedTransfers =
                    new ArrayList<>();

            for (Future<List<Transfer>> future : futures) {
                completedTransfers.addAll(
                        future.get(10, TimeUnit.SECONDS)
                );
            }

            List<Transfer> history =
                    alice.getOutgoingTransfers();

            assertEquals(50, history.size());

            assertEquals(
                    50,
                    new HashSet<>(history).size()
            );

            assertEquals(
                    new HashSet<>(completedTransfers),
                    new HashSet<>(history)
            );

            assertEquals(5000L, alice.getBalance());
            assertEquals(5000L, bob.getBalance());

            assertTrue(
                    bob.getOutgoingTransfers().isEmpty()
            );

        } finally {
            executor.shutdownNow();
        }
    }
}