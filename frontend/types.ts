import type { CREATE, HISTORY } from "./accounts";

// The API sends integer cents as strings to preserve 64-bit precision.
export interface Account {
  id: string;
  name: string;
  balance: string;
}

export interface Transfer {
  id: string;
  fromAccountId: string;
  toAccountId: string;
  amount: string;
  timestamp: string;
}

export type Action = "Deposit" | "Withdraw" | "Transfer";
export type Mode = Action | typeof CREATE | typeof HISTORY;
export interface Panel {
  mode: Mode;
  initial?: string;
}
export type OpenPanel = (mode: Mode, initial?: string) => void;
