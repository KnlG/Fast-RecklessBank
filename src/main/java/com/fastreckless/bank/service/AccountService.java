package com.fastreckless.bank.service;

import com.fastreckless.bank.exception.AccountNotFoundException;
import com.fastreckless.bank.model.Account;
import com.fastreckless.bank.repository.AccountRepository;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

import com.fastreckless.bank.model.Transfer;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(
            AccountRepository accountRepository
    ) {
        this.accountRepository = accountRepository;
    }

    public Account createAccount(String name) {
        Account account = new Account(name);

        return accountRepository.save(account);
    }

    public Account getAccount(UUID id) {
        return accountRepository.findById(id)
                .orElseThrow(
                        () -> new AccountNotFoundException(id)
                );
    }

    public List<Account> getAllAccounts() {
        return accountRepository.findAll();
    }

    public void deposit(UUID id, long amount) {
        Account account = getAccount(id);

        account.deposit(amount);
    }

    public void withdraw(UUID id, long amount) {
        Account account = getAccount(id);

        account.withdraw(amount);
    }

    public Transfer transfer(
            UUID fromId,
            UUID toId,
            long amount
    ) {
        Account sender = getAccount(fromId);
        Account recipient = getAccount(toId);

        return sender.transferTo(recipient, amount);
    }

    public List<Transfer> getOutgoingTransfers(UUID accountId) {
        Account account = getAccount(accountId);

        return account.getOutgoingTransfers();
    }
}