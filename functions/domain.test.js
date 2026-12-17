"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { DAY_MS, PLAN, hash, normalizeCode, expiryMillis, decideTransition, isProActive } = require("./domain");

test("plan duration and amount are explicit and deterministic", () => {
  assert.deepEqual(Object.keys(PLAN).sort(), ["ANNUAL", "TENURE_PRO", "TERM"]);
  assert.equal(PLAN.TERM.amount, 1200);
  assert.equal(PLAN.ANNUAL.amount, 2500);
  assert.equal(PLAN.TENURE_PRO.amount, 3200);
  assert.equal(expiryMillis("TERM", 1000), 1000 + 120 * DAY_MS);
  assert.equal(expiryMillis("ANNUAL", 1000), 1000 + 365 * DAY_MS);
  assert.throws(() => expiryMillis("FREE", 1000), /invalid plan/);
});

test("normalized activation codes are stable and reject invalid input", () => {
  assert.equal(normalizeCode(" ost-ann-7k4m9p "), "OST-ANN-7K4M9P");
  assert.equal(normalizeCode("OST - ANN - 7K4M9P"), "OST-ANN-7K4M9P");
  assert.throws(() => normalizeCode("abc"), /invalid activation code/);
  assert.throws(() => normalizeCode("OST/ANN/123456"), /invalid activation code/);
  assert.equal(hash("receipt").length, 64);
  assert.equal(hash("receipt"), hash("receipt"));
  assert.notEqual(hash("receipt"), hash("other"));
});

test("review transitions are one-way and repeat decisions are idempotent", () => {
  assert.deepEqual(decideTransition("PENDING", true), { status: "APPROVED", idempotent: false });
  assert.deepEqual(decideTransition("APPROVED", true), { status: "APPROVED", idempotent: true });
  assert.deepEqual(decideTransition("PENDING", false), { status: "REJECTED", idempotent: false });
  assert.deepEqual(decideTransition("REJECTED", false), { status: "REJECTED", idempotent: true });
  assert.throws(() => decideTransition("APPROVED", false), /already decided/);
  assert.throws(() => decideTransition("REJECTED", true), /already decided/);
});

test("paid access expires strictly at the server expiry boundary", () => {
  assert.equal(isProActive({ trialEndsAtMillis: 1500, subscriptionStatus: "FREE" }, 1499), true);
  assert.equal(isProActive({ trialEndsAtMillis: 1500, subscriptionStatus: "FREE" }, 1500), false);
  assert.equal(isProActive({ subscriptionStatus: "ACTIVE", proExpiresAtMillis: 1500 }, 1499), true);
  assert.equal(isProActive({ subscriptionStatus: "ACTIVE", proExpiresAtMillis: 1500 }, 1500), false);
  assert.equal(isProActive({ subscriptionStatus: "ACTIVE" }, 1000), false);
  assert.equal(isProActive(null, 1000), false);
});
