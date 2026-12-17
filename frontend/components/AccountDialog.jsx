import { useState, useEffect, useRef } from "react";
import { X } from "lucide-react";
import { createOperation } from "../api.js";
import { money, cents } from "../money.js";
import { CREATE, HISTORY, shortId } from "../accounts.js";
import TransferHistory from "./TransferHistory.jsx";

function AccountOptions({ accounts, exclude }) {
  return accounts.map(({ id, name }) =>
    id === exclude ? null : (
      <option key={id} value={id}>
        {name} · {shortId(id)}
      </option>
    ),
  );
}

export default function AccountDialog({
  mode,
  accounts,
  initial,
  close,
  done,
  open,
}) {
  const dialog = useRef(null);
  const [source, setSource] = useState(initial);
  const pending = useRef(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const creating = mode === CREATE;
  const account = accounts.find((a) => a.id === source);

  useEffect(() => {
    const node = dialog.current;
    node.showModal();
    return () => node.close();
  }, []);

  async function submit(e) {
    e.preventDefault();
    if (busy) return;
    setError("");
    try {
      if (!pending.current) {
        const { name, amount, toAccountId } = Object.fromEntries(
          new FormData(e.currentTarget),
        );
        if (creating && !name.trim()) throw Error("Enter an account name.");
        pending.current = createOperation(
          creating ? "" : `/${source}/${mode.toLowerCase()}`,
          creating
            ? { name: name.trim() }
            : { amount: cents(amount.trim()), toAccountId },
        );
      }
      setBusy(true);
      await pending.current();
      pending.current = null;
      done(creating ? "Account created" : mode + " successful");
    } catch (err) {
      setBusy(false);
      if (err.rejected) pending.current = null;
      setError(
        pending.current &&
          (err instanceof TypeError || err.name === "TimeoutError")
          ? "Result unknown. Retry here with the same request. Closing this form ends the retry."
          : err.message,
      );
    }
  }

  return (
    <dialog
      ref={dialog}
      onCancel={(e) => {
        e.preventDefault();
        if (!busy) close();
      }}
    >
      <div className="line">
        <h2>{mode}</h2>
        <button aria-label="Close" disabled={busy} onClick={close}>
          <X />
        </button>
      </div>
      {mode === HISTORY ? (
        <TransferHistory accounts={accounts} account={account} open={open} />
      ) : (
        <form onSubmit={submit}>
          <fieldset disabled={busy || !!pending.current}>
            {creating ? (
              <label>
                Account name
                <input
                  autoFocus
                  required
                  maxLength={120}
                  name="name"
                  placeholder="Enter a name"
                />
              </label>
            ) : (
              <>
                <label>
                  {mode === "Transfer" ? "From account" : "Account"}
                  <select
                    value={source}
                    onChange={(e) => setSource(e.target.value)}
                  >
                    <AccountOptions accounts={accounts} />
                  </select>
                </label>
                <small>Available balance · {money(account.balance)}</small>
                {mode === "Transfer" && (
                  <label>
                    To account
                    <select
                      key={source}
                      required
                      name="toAccountId"
                      defaultValue=""
                    >
                      <option disabled value="">
                        Select recipient
                      </option>
                      <AccountOptions accounts={accounts} exclude={source} />
                    </select>
                  </label>
                )}
                <label>
                  Amount (USD)
                  <input
                    required
                    inputMode="decimal"
                    placeholder="0.00"
                    name="amount"
                  />
                </label>
              </>
            )}
          </fieldset>
          <button className="primary" disabled={busy}>
            {busy ? "Processing…" : pending.current ? "Retry" : mode}
          </button>
        </form>
      )}
      {error && <p role="alert">{error}</p>}
    </dialog>
  );
}
