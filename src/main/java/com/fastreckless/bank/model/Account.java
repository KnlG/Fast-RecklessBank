package com.fastreckless.bank.model;

import com.fastreckless.bank.exception.BalanceOverflowException;
import com.fastreckless.bank.exception.InsufficientFundsException;
import com.fastreckless.bank.util.CircularBuffer;

import java.util.List;

import java.util.UUID;
import java.time.Instant;

/**
 * Stores the balance in cents. Transfers lock both accounts so other
 * requests can't see money leave one account before it reaches the other.
 */
public class Account {

    private final UUID id;
    private final String name;

    private long balance;

    private static final int HISTORY_CAPACITY = 50;

    private CircularBuffer<Transfer> outgoingTransfers;

    public Account(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Account name must not be empty"
            );
        }

        this.id = UUID.randomUUID();
        this.name = name;
        this.balance = 0L;
    }

    public synchronized void deposit(long amount) {
        validateAmount(amount);

        try {
            balance = Math.addExact(balance, amount);
        } catch (ArithmeticException e) {
            throw new BalanceOverflowException();
        }
    }

    public synchronized void withdraw(long amount) {
        validateAmount(amount);

        if (balance < amount) {
            throw new InsufficientFundsException();
        }

        balance -= amount;
    }

    public synchronized long getBalance() {
        return balance;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    private static void validateAmount(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Amount must be positive"
            );
        }
    }

    /**
     * Moves cents between accounts and records the transfer on the sender.
     * Both locks are acquired in UUID order so opposite transfers cannot
     * deadlock. Keep this method unsynchronized to avoid locking the sender
     * before determining which account comes first.
     */
    public Transfer transferTo(Account target, long amount) {

        validateAmount(amount);

        if (target == null) {
            throw new IllegalArgumentException(
                    "Target account must not be null"
            );
        }

        if (this.id.equals(target.id)) {
            throw new IllegalArgumentException(
                    "Cannot transfer to the same account"
            );
        }

        Account first = this.id.compareTo(target.id) < 0
                ? this
                : target;

        Account second = first == this
                ? target
                : this;

        synchronized (first) {
            synchronized (second) {

                // Phase 1: Validate
                if (this.balance < amount) {
                    throw new InsufficientFundsException();
                }

                long newTargetBalance;

                try {
                    newTargetBalance = Math.addExact(
                            target.balance,
                            amount
                    );
                } catch (ArithmeticException e) {
                    throw new BalanceOverflowException();
                }

                // Phase 2: Prepare
                Transfer transfer = new Transfer(
                        UUID.randomUUID(),
                        this.id,
                        target.id,
                        amount,
                        Instant.now()
                );

                if (outgoingTransfers == null) {
                    outgoingTransfers =
                            new CircularBuffer<>(HISTORY_CAPACITY);
                }

                // Phase 3: Commit
                this.balance -= amount;
                target.balance = newTargetBalance;

                outgoingTransfers.add(transfer);

                return transfer;
            }
        }
    }

    public synchronized List<Transfer> getOutgoingTransfers() {
        if (outgoingTransfers == null) {
            return List.of();
        }

        return outgoingTransfers.newestFirst();
    }
}
