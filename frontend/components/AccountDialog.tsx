import type { SubmitEvent } from "react";
import type { Account, Panel, OpenPanel } from "../types";
import { useState, useEffect, useRef } from "react";
import { X } from "lucide-react";
import { ApiError, createOperation } from "../api";
import { money, cents } from "../money";
import { CREATE, HISTORY, shortId } from "../accounts";
import TransferHistory from "./TransferHistory";

interface AccountDialogProps extends Panel {
  accounts: Account[];
  close: () => void;
  done: (message: string) => void;
  open: OpenPanel;
}

interface AccountOptionsProps {
  accounts: Account[];
  exclude?: string;
}

function AccountOptions({ accounts, exclude }: AccountOptionsProps) {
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
}: AccountDialogProps) {
  const dialog = useRef<HTMLDialogElement>(null);
  const [source, setSource] = useState(initial);
  const pending = useRef<ReturnType<typeof createOperation> | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const creating = mode === CREATE;
  const account = accounts.find((a) => a.id === source);

  useEffect(() => {
    const node = dialog.current;
    if (!node) return;
    node.showModal();
    return () => node.close();
  }, []);

  const submit = async (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (busy) return;
    setError("");
    try {
      if (!pending.current) {
        const form = new FormData(e.currentTarget);
        const name = String(form.get("name") ?? "").trim();
        const amount = String(form.get("amount") ?? "").trim();
        const toAccountId = form.get("toAccountId")?.toString();
        if (creating && !name) throw Error("Enter an account name.");
        pending.current = createOperation(
          creating ? "" : `/${source}/${mode.toLowerCase()}`,
          creating
            ? { name }
            : { amount: cents(amount), toAccountId },
        );
      }
      setBusy(true);
      await pending.current();
      pending.current = null;
      done(creating ? "Account created" : mode + " successful");
    } catch (err) {
      setBusy(false);
      // The server may have finished before the timeout.
      // Reuse the same key on retry to avoid sending money twice.
      if (err instanceof ApiError && err.rejected) pending.current = null;
      setError(
        pending.current &&
          (err instanceof TypeError ||
            (err instanceof Error && err.name === "TimeoutError"))
          ? "Result unknown. Retry here with the same request. Closing this form ends the retry."
          : err instanceof Error
            ? err.message
            : "Operation failed.",
      );
    }
  };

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
      {!creating && !account ? (
        <p role="alert">Account unavailable.</p>
      ) : mode === HISTORY && account ? (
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
                {account && (
                  <small>Available balance · {money(account.balance)}</small>
                )}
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
