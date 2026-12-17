// Use BigInt so rounding never drops a cent, even for large amounts.
export function cents(input: string) {
  if (!/^\d{1,17}(\.\d{1,2})?$/.test(input))
    throw Error("Enter an amount with up to two decimal places.");
  const [whole, fraction = ""] = input.split(".");
  const value = BigInt(whole + fraction.padEnd(2, "0"));
  if (!value || value > 9223372036854775807n)
    throw Error(
      "Enter an amount between $0.01 and $92,233,720,368,547,758.07.",
    );
  return String(value);
}

export function money(value: string | bigint) {
  const amount = BigInt(value);
  return (
    "$" +
    (amount / 100n).toLocaleString("en-US") +
    "." +
    String(amount % 100n).padStart(2, "0")
  );
}
