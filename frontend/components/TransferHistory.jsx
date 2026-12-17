import { useEffect, useState } from "react";
import { request } from "../api.js";
import { money } from "../money.js";
import { shortId } from "../accounts.js";
import Actions from "./Actions.jsx";

export default function TransferHistory({ accounts, account, open }) {
  const [items, setItems] = useState(null);
  const [error, setError] = useState("");
  const source = account.id;

  useEffect(() => {
    const controller = new AbortController();
    request(`/${source}/transfers`, { signal: controller.signal })
      .then(setItems)
      .catch((err) => {
        if (!controller.signal.aborted) setError(err.message);
      });
    return () => controller.abort();
  }, [source]);

  return (
    <>
      <h3>
        {account.name} · {money(account.balance)}
      </h3>
      <small>{source}</small>
      <Actions
        open={(action) => open(action, source)}
        count={accounts.length}
      />
      <strong>Last 50 outgoing transfers</strong>
      {!error && !items && <p>Loading…</p>}
      {items?.length === 0 && <p>No outgoing transfers yet.</p>}
      {items?.map((t) => (
        <div className="line entry" key={t.id}>
          <div>
            {accounts.find((a) => a.id === t.toAccountId)?.name} ·{" "}
            {shortId(t.toAccountId)}
            <small>{new Date(t.timestamp).toLocaleString()}</small>
          </div>
          <b>−{money(t.amount)}</b>
        </div>
      ))}

      {error && <p role="alert">{error}</p>}
    </>
  );
}
