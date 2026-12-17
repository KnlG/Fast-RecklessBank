import type { Account, Mode, Panel } from "./types";
import { useState, useEffect } from "react";
import { Plus, RefreshCw } from "lucide-react";
import { request } from "./api";
import { CREATE, HISTORY } from "./accounts";
import Actions from "./components/Actions";
import AccountList from "./components/AccountList";
import AccountDialog from "./components/AccountDialog";

export default function App() {
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [query, setQuery] = useState("");
  const [panel, setPanel] = useState<Panel | null>(null);
  const [notice, setNotice] = useState("");

  useEffect(() => {
    refresh();
  }, []);

  useEffect(() => {
    if (notice) {
      const timer = setTimeout(() => setNotice(""), 3200);
      return () => clearTimeout(timer);
    }
  }, [notice]);

  async function refresh() {
    setLoading(true);
    setError("");
    try {
      const fetchedAccounts = await request<Account[]>();
      fetchedAccounts.sort((a, b) => {
        const byName = a.name.localeCompare(b.name);
        return byName || a.id.localeCompare(b.id);
      });
      setAccounts(fetchedAccounts);
    } catch {
      setError(
        "Couldn’t refresh accounts. Check the bank service and try again.",
      );
    } finally {
      setLoading(false);
    }
  }

  const open = (mode: Mode, initial = accounts[0]?.id) => {
    setPanel({ mode, initial });
  };

  const done = (message: string) => {
    setNotice(message);
    setPanel(null);
    setQuery("");
    refresh();
  };

  return (
    <>
      <header>
        <div className="wrap line">
          <div className="brand">
            <svg width="39" height="34" viewBox="0 0 39 34" fill="#087657">
              <path d="M11 3h27l-3 7H8zm-5 11h22l-3 7H3zm-4 11h12l-3 7H0z" />
            </svg>
            Fast &amp; Reckless Bank
          </div>
        </div>
      </header>
      <main className="wrap">
        <div className="line heading">
          <h1>Overview</h1>
          <button
            className="border"
            aria-label="Refresh accounts"
            disabled={loading}
            onClick={refresh}
          >
            <RefreshCw />
          </button>
          <button
            className="primary"
            disabled={loading || !!error}
            onClick={() => open(CREATE)}
          >
            <Plus />
            New account
          </button>
        </div>
        {error && <p role="alert">{error}</p>}
        <section className="hero">
          <Actions open={open} count={loading || error ? 0 : accounts.length} />
        </section>
        <AccountList
          accounts={accounts}
          loading={loading}
          error={error}
          query={query}
          setQuery={setQuery}
          onSelect={(id) => open(HISTORY, id)}
        />
      </main>
      {panel && (
        <AccountDialog
          key={panel.mode}
          {...panel}
          accounts={accounts}
          open={open}
          close={() => setPanel(null)}
          done={done}
        />
      )}
      {notice && <div role="status">{notice}</div>}
    </>
  );
}
