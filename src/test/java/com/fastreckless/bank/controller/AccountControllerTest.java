package com.fastreckless.bank.controller;

import com.fastreckless.bank.exception.InsufficientFundsException;
import com.fastreckless.bank.model.Account;
import com.fastreckless.bank.idempotency.IdempotencyService;
import org.springframework.context.annotation.Import;
import com.fastreckless.bank.service.AccountService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(IdempotencyService.class)
@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @Test
    void shouldRejectMissingIdempotencyKeyBeforeCreatingAccount() throws Exception {
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alice\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_REQUIRED_HEADER"))
                .andExpect(jsonPath("$.message").value("Provide a UUID in the Idempotency-Key header."));

        verifyNoInteractions(accountService);
    }

    @Test
    void shouldCreateAccount() throws Exception {

        Account account = new Account("Alice");

        when(accountService.createAccount("Alice"))
                .thenReturn(account);

        mockMvc.perform(post("/api/accounts")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Alice"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id")
                        .value(account.getId().toString()))
                .andExpect(jsonPath("$.name")
                        .value("Alice"))
                .andExpect(jsonPath("$.balance")
                        .value("0"))
                .andExpect(header().string(
                        "Location",
                        "/api/accounts/" + account.getId()
                ));

        verify(accountService).createAccount("Alice");
    }

    @Test
    void shouldRejectBlankAccountName() throws Exception {

        mockMvc.perform(post("/api/accounts")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "name": "   "
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.name")
                        .exists());

        verifyNoInteractions(accountService);
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {

        mockMvc.perform(post("/api/accounts")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_REQUEST_BODY"));

        verifyNoInteractions(accountService);
    }

    @Test
    void shouldReturnConflictWhenFundsAreInsufficient()
            throws Exception {

        UUID id = UUID.randomUUID();

        doThrow(new InsufficientFundsException())
                .when(accountService)
                .withdraw(id, 5000L);

        mockMvc.perform(post("/api/accounts/{id}/withdraw", id)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": "5000"
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("INSUFFICIENT_FUNDS"));

        verify(accountService).withdraw(id, 5000L);
    }
}