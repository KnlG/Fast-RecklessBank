package com.fastreckless.bank.controller;

import com.fastreckless.bank.dto.*;
import com.fastreckless.bank.idempotency.IdempotencyService;
import com.fastreckless.bank.idempotency.RequestFingerprint;
import com.fastreckless.bank.model.Account;
import com.fastreckless.bank.model.Transfer;
import com.fastreckless.bank.service.AccountService;
import com.fastreckless.bank.util.MoneyParser;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final IdempotencyService idempotencyService;

    public AccountController(AccountService accountService, IdempotencyService idempotencyService) {
        this.accountService = accountService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @RequestHeader("Idempotency-Key")
            UUID idempotencyKey,

            @Valid @RequestBody CreateAccountRequest request
    ) {
        AccountResponse account = idempotencyService.execute(
                idempotencyKey,

                RequestFingerprint.createAccount(request.name()),

                AccountResponse.class,

                () -> AccountResponse.from(
                        accountService.createAccount(request.name())
                )
        );
        return ResponseEntity.created(URI.create("/api/accounts/" + account.id())).body(account);
    }

    @GetMapping
    public List<AccountResponse> getAllAccounts() {
        return accountService.getAllAccounts()
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public AccountResponse getAccount(
            @PathVariable UUID id
    ) {
        return AccountResponse.from(
                accountService.getAccount(id)
        );
    }

    @PostMapping("/{id}/deposit")
    public AccountResponse deposit(
            @PathVariable UUID id,

            @RequestHeader("Idempotency-Key")
            UUID idempotencyKey,

            @Valid @RequestBody AmountRequest request
    ) {
        long amount = MoneyParser.parsePositiveCents(request.amount());

        return idempotencyService.execute(
                idempotencyKey,

                RequestFingerprint.deposit(id, amount),

                AccountResponse.class,

                () -> {
                    accountService.deposit(id, amount);

                    return AccountResponse.from(
                            accountService.getAccount(id)
                    );
                }
        );
    }

    @PostMapping("/{id}/withdraw")
    public AccountResponse withdraw(
            @PathVariable UUID id,

            @RequestHeader("Idempotency-Key")
            UUID idempotencyKey,

            @Valid @RequestBody AmountRequest request
    ) {
        long amount = Long.parseLong(request.amount());

        return idempotencyService.execute(
                idempotencyKey,

                RequestFingerprint.withdraw(id, amount),

                AccountResponse.class,

                () -> {
                    accountService.withdraw(id, amount);

                    return AccountResponse.from(
                            accountService.getAccount(id)
                    );
                }
        );
    }

    @PostMapping("/{id}/transfer")
    public TransferResponse transfer(
            @PathVariable UUID id,

            @RequestHeader("Idempotency-Key")
            UUID idempotencyKey,

            @Valid @RequestBody TransferRequest request
    ) {
        long amount = MoneyParser.parsePositiveCents(request.amount());

        UUID recipientId = request.toAccountId();

        return idempotencyService.execute(
                idempotencyKey,

                RequestFingerprint.transfer(
                        id,
                        recipientId,
                        amount
                ),

                TransferResponse.class,

                () -> TransferResponse.from(
                        accountService.transfer(
                                id,
                                recipientId,
                                amount
                        )
                )
        );
    }

    @GetMapping("/{id}/transfers")
    public List<TransferResponse> getOutgoingTransfers(
            @PathVariable UUID id
    ) {
        return accountService.getOutgoingTransfers(id)
                .stream()
                .map(TransferResponse::from)
                .toList();
    }
}