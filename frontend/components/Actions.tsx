import type { Action } from "../types";
import { ArrowDownLeft, ArrowUpRight, ArrowRightLeft } from "lucide-react";

interface ActionsProps {
  open: (action: Action) => void;
  count: number;
}

const actions = [
  ["Deposit", ArrowDownLeft],
  ["Withdraw", ArrowUpRight],
  ["Transfer", ArrowRightLeft],
] as const;

export default function Actions({ open, count }: ActionsProps) {
  return (
    <div className="actions">
      {actions.map(([name, Icon]) => (
        <button
          key={name}
          onClick={() => open(name)}
          disabled={count < (name === "Transfer" ? 2 : 1)}
        >
          <Icon />
          {name}
        </button>
      ))}
    </div>
  );
}
