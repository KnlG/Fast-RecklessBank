import type { Account } from "../types";
import { useState } from "react";
import { Search, ChevronRight, Landmark, Eye, EyeOff } from "lucide-react";
import { shortId } from "../accounts";
import { money } from "../money";

const colors = ["#dbf3e7", "#e6e4ff", "#fce6cd", "#dcecff"];

function initials(name: string) {
  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((word) => word[0])
    .join("")
    .toUpperCase();
}

interface AccountListProps {
  accounts: Account[];
  loading: boolean;
  error: string;
  query: string;
  setQuery: (query: string) => void;
  onSelect: (id: string) => void;
}

export default function AccountList({
  accounts,
  loading,
  error,
  query,
  setQuery,
  onSelect,
}: AccountListProps) {
  const [hidden, setHidden] = useState(false);
  const search = query.trim().toLowerCase();
  const visible = accounts.filter(({ name, id }) =>
    `${name} ${id}`.toLowerCase().includes(search),
  );

  return (
    <section className="list">
      <div className="line toolbar">
        <h2>Accounts</h2>
        <b className="count">{accounts.length}</b>
        <button
          aria-label={hidden ? "Show balances" : "Hide balances"}
          onClick={() => setHidden(!hidden)}
        >
          {hidden ? <EyeOff /> : <Eye />}
        </button>
        <label className="search">
          <Search />
          <input
            type="search"
            aria-label="Search accounts"
            placeholder="Search accounts"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </label>
      </div>
      <div className="row labels">
        <span>Account name</span>
        <span>Account ID</span>
        <span>Balance</span>
      </div>
      {visible.map((a) => (
        <button
          className="row"
          disabled={loading || !!error}
          key={a.id}
          onClick={() => onSelect(a.id)}
        >
          <span className="person">
            <b
              style={{
                background: colors[parseInt(a.id[0], 16) % colors.length],
              }}
            >
              {initials(a.name)}
            </b>
            {a.name}
          </span>
          <span className="id" title={a.id}>
            {shortId(a.id)}
          </span>
          <strong>{hidden ? "••••••" : money(a.balance)}</strong>
          <ChevronRight />
        </button>
      ))}
      {!visible.length && (
        <div className="empty">
          <Landmark />
          <h3>
            {loading
              ? "Loading accounts…"
              : error
                ? "Accounts unavailable"
                : accounts.length
                  ? "No matching accounts"
                  : "No accounts yet"}
          </h3>
          {!loading &&
            !error &&
            (accounts.length ? (
              <button onClick={() => setQuery("")}>Clear search</button>
            ) : (
              "Create your first account to get started."
            ))}
        </div>
      )}
    </section>
  );
}
