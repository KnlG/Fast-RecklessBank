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

- Account names must be unique ignoring case and surrounding whitespace.
- Amounts and balances are strings in cents. Send positive whole cents without leading zeros. For example, `"1250"` represents 12.50.
- Every POST requires `Content-Type: application/json` and an `Idempotency-Key` header containing a UUID. Generate a fresh key for each new operation. Reuse the same key when retrying the same request. The server caches successful results for one hour. Reusing a cached key for a different request returns HTTP 409.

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

## Test and build

Run these commands from the repository root after installing the frontend dependencies.

```sh
./mvnw test
npm --prefix frontend test
./mvnw package
npm --prefix frontend run build
```

Maven writes the backend JAR to `target/`. Vite writes the frontend files to `frontend/dist/`.
