package com.fastreckless.bank.integration;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@SpringBootTest
@AutoConfigureMockMvc
class BankIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldRejectDuplicateNameIgnoringCaseAndOuterWhitespace() throws Exception {
        createAccount("Savings");

        mockMvc.perform(post("/api/accounts")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  sAVINGS  "}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ACCOUNT_NAME"));
    }

    private UUID createAccount(String name) throws Exception {

        String body = objectMapper.writeValueAsString(
                Map.of("name", name)
        );

        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balance").value("0"))
                .andReturn();

        JsonNode json = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        return UUID.fromString(json.get("id").asString());
    }

    private void deposit(UUID id, long amount) throws Exception {

        mockMvc.perform(post("/api/accounts/{id}/deposit", id)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("amount", Long.toString(amount))
                        )))
                .andExpect(status().isOk());
    }

    private void assertBalance(UUID id, long expected)
            throws Exception {

        mockMvc.perform(get("/api/accounts/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance")
                        .value(Long.toString(expected)));
    }

    private void transfer(UUID from, UUID to, long amount)
            throws Exception {

        mockMvc.perform(post("/api/accounts/{id}/transfer", from)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of(
                                        "toAccountId", to.toString(),
                                        "amount", Long.toString(amount)
                                )
                        )))
                .andExpect(status().isOk());
    }

    @Test
    void shouldCompleteBankingWorkflow() throws Exception {

        UUID alice = createAccount("Alice " + UUID.randomUUID());
        UUID bob = createAccount("Bob " + UUID.randomUUID());

        deposit(alice, 10000L);

        mockMvc.perform(post("/api/accounts/{id}/withdraw", alice)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": "2000"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value("8000"));

        transfer(alice, bob, 3000L);

        assertBalance(alice, 5000L);
        assertBalance(bob, 3000L);

        mockMvc.perform(get("/api/accounts/{id}/transfers", alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value("3000"))
                .andExpect(jsonPath("$[0].fromAccountId")
                        .value(alice.toString()))
                .andExpect(jsonPath("$[0].toAccountId")
                        .value(bob.toString()));

        mockMvc.perform(get("/api/accounts/{id}/transfers", bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldNotModifyAccountsWhenTransferFails()
            throws Exception {

        UUID alice = createAccount("Alice " + UUID.randomUUID());
        UUID bob = createAccount("Bob " + UUID.randomUUID());

        deposit(alice, 1000L);

        mockMvc.perform(post("/api/accounts/{id}/transfer", alice)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of(
                                        "toAccountId", bob.toString(),
                                        "amount", "2000"
                                )
                        )))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("INSUFFICIENT_FUNDS"));

        assertBalance(alice, 1000L);
        assertBalance(bob, 0L);

        mockMvc.perform(get("/api/accounts/{id}/transfers", alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldNotDebitSenderWhenRecipientOverflows()
            throws Exception {

        UUID alice = createAccount("Alice " + UUID.randomUUID());
        UUID bob = createAccount("Bob " + UUID.randomUUID());

        deposit(alice, 1000L);
        deposit(bob, Long.MAX_VALUE);

        mockMvc.perform(post("/api/accounts/{id}/transfer", alice)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of(
                                        "toAccountId", bob.toString(),
                                        "amount", "100"
                                )
                        )))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("BALANCE_OVERFLOW"));

        assertBalance(alice, 1000L);
        assertBalance(bob, Long.MAX_VALUE);

        mockMvc.perform(get("/api/accounts/{id}/transfers", alice))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0",
            "-100",
            "",
            "abc",
            "10.50",
            "0010",
            "9223372036854775808",
            "999999999999999999999999"
    })
    void shouldRejectInvalidDepositAmounts(String amount)
            throws Exception {

        UUID id = createAccount("Alice " + UUID.randomUUID());

        mockMvc.perform(post("/api/accounts/{id}/deposit", id)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("amount", amount)
                        )))
                .andExpect(status().isBadRequest());

        assertBalance(id, 0L);
    }

    @Test
    void shouldSupportMaximumLongBalance()
            throws Exception {

        UUID id = createAccount("Alice " + UUID.randomUUID());

        deposit(id, Long.MAX_VALUE);

        assertBalance(id, Long.MAX_VALUE);

        mockMvc.perform(post("/api/accounts/{id}/deposit", id)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": "1"
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("BALANCE_OVERFLOW"));

        assertBalance(id, Long.MAX_VALUE);
    }

    @Test
    void shouldReturnOnlyLast50OutgoingTransfers()
            throws Exception {

        UUID alice = createAccount("Alice " + UUID.randomUUID());
        UUID bob = createAccount("Bob " + UUID.randomUUID());

        deposit(alice, 10000L);

        for (int i = 1; i <= 60; i++) {
            transfer(alice, bob, i);
        }

        MvcResult result = mockMvc.perform(
                        get("/api/accounts/{id}/transfers", alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(50))
                .andReturn();

        JsonNode history = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        for (int i = 0; i < 50; i++) {
            assertEquals(
                    Long.toString(60L - i),
                    history.get(i).get("amount").asString()
            );
        }

        assertBalance(alice, 8170L);
        assertBalance(bob, 1830L);
    }

    @Test
    void shouldHandleConcurrentDepositRequests()
            throws Exception {

        UUID id = createAccount("Concurrent Alice");

        int threadCount = 8;
        int depositsPerThread = 100;
        long amount = 100L;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {

                futures.add(executor.submit(() -> {

                    start.await();

                    for (int j = 0; j < depositsPerThread; j++) {
                        deposit(id, amount);
                    }

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }

            long expectedBalance =
                    threadCount * depositsPerThread * amount;

            assertBalance(id, expectedBalance);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldPreventConcurrentOverdrafts()
            throws Exception {

        UUID id = createAccount("Alice " + UUID.randomUUID());

        deposit(id, 10000L);

        int requestCount = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(requestCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<Integer>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < requestCount; i++) {

                futures.add(executor.submit(() -> {

                    start.await();

                    return mockMvc.perform(
                                    post("/api/accounts/{id}/withdraw", id)
                                            .header("Idempotency-Key", UUID.randomUUID().toString())
                                            .contentType(
                                                    MediaType.APPLICATION_JSON
                                            )
                                            .content("""
                                                {
                                                    "amount": "1000"
                                                }
                                                """))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }

            start.countDown();

            int successful = 0;
            int rejected = 0;

            for (Future<Integer> future : futures) {

                int status = future.get(30, TimeUnit.SECONDS);

                if (status == 200) {
                    successful++;
                } else if (status == 409) {
                    rejected++;
                } else {
                    fail("Unexpected HTTP status: " + status);
                }
            }

            assertEquals(10, successful);
            assertEquals(10, rejected);

            assertBalance(id, 0L);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldHandleConcurrentBidirectionalTransfers()
            throws Exception {

        UUID alice = createAccount("Alice " + UUID.randomUUID());
        UUID bob = createAccount("Bob " + UUID.randomUUID());

        deposit(alice, 100000L);
        deposit(bob, 100000L);

        int threadCount = 8;
        int transfersPerThread = 100;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {

                boolean forward = i % 2 == 0;

                futures.add(executor.submit(() -> {

                    start.await();

                    UUID from = forward ? alice : bob;
                    UUID to = forward ? bob : alice;

                    for (int j = 0; j < transfersPerThread; j++) {
                        transfer(from, to, 100L);
                    }

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }

            assertBalance(alice, 100000L);
            assertBalance(bob, 100000L);

            mockMvc.perform(
                            get("/api/accounts/{id}/transfers", alice))
                    .andExpect(jsonPath("$.length()").value(50));

            mockMvc.perform(
                            get("/api/accounts/{id}/transfers", bob))
                    .andExpect(jsonPath("$.length()").value(50));

        } finally {
            executor.shutdownNow();
        }
    }
}
