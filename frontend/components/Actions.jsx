import { ArrowDownLeft, ArrowUpRight, ArrowRightLeft } from "lucide-react";

const actions = {
  Deposit: ArrowDownLeft,
  Withdraw: ArrowUpRight,
  Transfer: ArrowRightLeft,
};

export default function Actions({ open, count }) {
  return (
    <div className="actions">
      {Object.entries(actions).map(([name, Icon]) => (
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
