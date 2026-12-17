# Bank

A local banking demo with a Spring Boot REST API and a React frontend. Create accounts, deposit and withdraw funds, transfer money between accounts, and review each account's last 50 outgoing transfers.

**Restarting the backend clears all accounts, balances, and transfer history.** The app stores data in memory and requires no database.

## Run locally

Install JDK 21 and Node.js 22.12 or later with npm. The repository includes the Maven wrapper. On Windows, use `mvnw.cmd` in place of `./mvnw`.

Start the API from the repository root.

```sh
./mvnw spring-boot:run
```

In a second terminal, start the frontend from the repository root.

```sh
cd frontend
npm ci
npm run dev
```

Open the URL Vite prints, usually <http://localhost:5173>. Vite forwards requests under `/api/` to `http://127.0.0.1:8080`. Set `BANK_API` before starting Vite if the backend runs elsewhere.

To try a transfer, create two accounts, deposit funds into the first, then send part of its balance to the second. Select the sending account to see the transfer in its history.

## REST API

All paths below are relative to `http://localhost:8080/api/accounts`. Replace `{id}` with an account UUID.

| Method | Path | Action | JSON body |
| --- | --- | --- | --- |
| GET | Base URL | List accounts | — |
| POST | Base URL | Create an account | `{"name":"Alex"}` |
| GET | `/{id}` | Get an account and its balance | — |
| POST | `/{id}/deposit` | Deposit funds | `{"amount":"1250"}` |
| POST | `/{id}/withdraw` | Withdraw funds | `{"amount":"500"}` |
| POST | `/{id}/transfer` | Send funds from this account | `{"toAccountId":"<recipient-uuid>","amount":"250"}` |
| GET | `/{id}/transfers` | List outgoing transfers | — |

- Account names must be nonblank, at most 120 characters, and unique ignoring case and surrounding whitespace.
- Amounts and balances are strings in cents. Enter `12.50` in the UI or send `"1250"` through the API. Amounts must be positive whole cents without leading zeros. The maximum amount or balance is `9223372036854775807` cents.
- Every POST requires `Content-Type: application/json` and an `Idempotency-Key` header containing a UUID. Generate a fresh key for each new operation.

### Create an account and list accounts

```sh
accounts=http://localhost:8080/api/accounts
curl -i "$accounts" \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 19ab307c-14ca-4e7c-bbad-6556295af7f2' \
  -d '{"name":"Alex"}'

curl "$accounts"
```

A successful creation returns HTTP 201 with the account's `id`, `name`, and `balance`. Use the returned `id` in the account-specific paths above.

### Transfer funds

In the same shell, create a second account and replace both placeholders with the returned IDs. This example uses `uuidgen` to generate a separate key for each operation.

```sh
sender='<first-account-uuid>'
recipient='<second-account-uuid>'
deposit_key=$(uuidgen)
transfer_key=$(uuidgen)

curl "$accounts/$sender/deposit" \
  -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $deposit_key" \
  -d '{"amount":"1250"}'

curl "$accounts/$sender/transfer" \
  -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $transfer_key" \
  -d "{\"toAccountId\":\"$recipient\",\"amount\":\"250\"}"

curl "$accounts/$sender/transfers"
```

With two new accounts, the sender now has `"1000"` cents and the recipient has `"250"`. History lists outgoing transfers newest first. Each entry includes `id`, `fromAccountId`, `toAccountId`, `amount`, and `timestamp`. Deposits, withdrawals, and incoming transfers do not appear here.

### Retry a request

If a connection drops before you receive a response, repeat only the affected request with the **same key, path, and body**. In the UI, retry in the same open form. Closing it discards the key.

Concurrent duplicates wait for the first operation to finish. The server replays its original result, including any failure during execution. For example, if a withdrawal fails for insufficient funds, depositing money and retrying with the old key still returns that failure. Use a new key for a new withdrawal. To see the current balance after a replay, fetch the account again.

The UI stops retries one hour after creating the request. The backend removes completed entries during periodic cleanup once they are at least one hour old. After that window or a backend restart, check the account before resubmitting because the operation could run again.

### API errors

The [exception handler](src/main/java/com/fastreckless/bank/exception/GlobalExceptionHandler.java) returns `code`, `message`, `timestamp`, and `details`. For validation errors, `details` maps field names to messages.

| HTTP status | Meaning |
| --- | --- |
| 400 | Check the JSON, UUIDs, name, and amount. Transfers require two distinct accounts. |
| 404 | An account ID was not found. |
| 409 | Check `code` for `DUPLICATE_ACCOUNT_NAME`, `INSUFFICIENT_FUNDS`, `BALANCE_OVERFLOW`, or `IDEMPOTENCY_CONFLICT` (same key, different request). |
| 503 | All 100,000 idempotency slots are occupied. Retry later with the same key. |

## Test and build

Run these commands from the repository root after installing the frontend dependencies.

```sh
./mvnw test
npm --prefix frontend test
./mvnw package
npm --prefix frontend run build
```

Maven writes the backend JAR to `target/`. Vite writes the frontend files to `frontend/dist/`.
