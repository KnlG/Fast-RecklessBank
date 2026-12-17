import test from "node:test";
import assert from "node:assert/strict";
import { createOperation, request } from "./api.ts";

test("retry preserves the URL, UUID and payload after a lost response", async (t) => {
  const send = t.mock.method(globalThis, "fetch", async () =>
    Response.json({}),
  );
  send.mock.mockImplementationOnce(async () => {
    throw new TypeError("offline");
  });
  const body = { amount: "100", toAccountId: "recipient" };
  const transfer = createOperation("/source/transfer", body);
  await assert.rejects(transfer, /offline/);
  body.amount = "200";
  await transfer();
  await createOperation("/source/transfer", { ...body, amount: "100" })();
  const [first, retry, next] = send.mock.calls.map((c) => c.arguments);
  assert.equal(first[0], "/api/accounts/source/transfer");
  assert.equal(first[0], retry[0]);
  assert.equal(first[1].method, "POST");
  assert.equal(JSON.parse(retry[1].body).amount, "100");
  const key = first[1].headers["Idempotency-Key"];
  assert.match(key, /^[0-9a-f-]{36}$/);
  assert.equal(retry[1].headers["Idempotency-Key"], key);
  assert.notEqual(next[1].headers["Idempotency-Key"], key);
});

test("reads omit the key and confirmed business errors end an attempt", async (t) => {
  const send = t.mock.method(globalThis, "fetch", async () =>
    Response.json(
      { code: "INSUFFICIENT_FUNDS", message: "Insufficient funds" },
      { status: 409 },
    ),
  );
  send.mock.mockImplementationOnce(async () => Response.json([]));
  await request();
  assert.equal(send.mock.calls[0].arguments[1], undefined);
  await assert.rejects(createOperation("/source/withdraw", { amount: "1" }), {
    rejected: true,
    message: "Insufficient funds",
  });
});

test("expired retries never reach the server", async (t) => {
  const send = t.mock.method(globalThis, "fetch", async () =>
    Response.json({}),
  );
  const now = Date.now();
  t.mock.method(Date, "now", () => now);
  const deposit = createOperation("/source/deposit", { amount: "1" });
  await deposit();
  Date.now.mock.mockImplementation(() => now + 3600000);
  await assert.rejects(deposit, /expired/);
  assert.equal(send.mock.callCount(), 1);
});
