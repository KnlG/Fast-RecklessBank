package com.fastreckless.bank.service;

import com.fastreckless.bank.exception.AccountNotFoundException;
import com.fastreckless.bank.model.Account;
import com.fastreckless.bank.repository.AccountRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountServiceTest {

    private AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(
                new AccountRepository()
        );
    }

    @Test
    void shouldCreateAccount() {
        Account account = service.createAccount("Alice");

        assertEquals(0L, account.getBalance());

        assertSame(
                account,
                service.getAccount(account.getId())
        );
    }

    @Test
    void shouldDepositAndWithdraw() {
        Account account = service.createAccount("Alice");

        service.deposit(account.getId(), 10000L);
        service.withdraw(account.getId(), 3000L);

        assertEquals(7000L, account.getBalance());
    }

    @Test
    void shouldRejectUnknownAccount() {
        assertThrows(
                AccountNotFoundException.class,
                () -> service.deposit(
                        UUID.randomUUID(),
                        1000L
                )
        );
    }

    @Test
    void shouldNotDebitSenderWhenRecipientDoesNotExist() {
        Account alice = service.createAccount("Alice");

        service.deposit(alice.getId(), 10000L);

        assertThrows(
                AccountNotFoundException.class,
                () -> service.transfer(
                        alice.getId(),
                        UUID.randomUUID(),
                        3000L
                )
        );

        assertEquals(10000L, alice.getBalance());
    }
}