import test from "node:test";
import assert from "node:assert/strict";
import { cents, money } from "./money.js";

test("exact cents and totals", () => {
  assert.equal(cents("0.01"), "1");
  assert.equal(cents("002.3"), "230");
  assert.equal(
    money(cents("92233720368547758.07")),
    "$92,233,720,368,547,758.07",
  );
  assert.equal(money(18446744073709551614n), "$184,467,440,737,095,516.14");
});
test("invalid amounts", () => {
  for (const input of ["0", "-1", "0.001", "1e4", "92233720368547758.08"])
    assert.throws(() => cents(input));
});
