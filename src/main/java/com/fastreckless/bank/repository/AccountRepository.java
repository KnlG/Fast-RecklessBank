package com.fastreckless.bank.repository;

import com.fastreckless.bank.exception.DuplicateAccountNameException;
import com.fastreckless.bank.model.Account;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class AccountRepository {

    private final ConcurrentMap<UUID, Account> accounts =
            new ConcurrentHashMap<>();

    private final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    // Save one account at a time so two requests can't claim the same name.
    public synchronized Account save(Account account) {
        String name = account.getName().strip();
        if (!names.add(name)) {
            throw new DuplicateAccountNameException();
        }

        Account existing = accounts.putIfAbsent(
                account.getId(),
                account
        );

        if (existing != null) {
            names.remove(name);
            throw new IllegalStateException(
                    "Account already exists"
            );
        }

        return account;
    }

    public Optional<Account> findById(UUID id) {
        return Optional.ofNullable(accounts.get(id));
    }

    public List<Account> findAll() {
        return List.copyOf(accounts.values());
    }
}