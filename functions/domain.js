"use strict";

const crypto = require("node:crypto");
const DAY_MS = 24 * 60 * 60 * 1000;
const PLAN = Object.freeze({
  TERM: Object.freeze({ amount: 1200, durationDays: 120 }),
  ANNUAL: Object.freeze({ amount: 2500, durationDays: 365 }),
  TENURE_PRO: Object.freeze({ amount: 3200, durationDays: 365 }),
});

function hash(value) {
  return crypto.createHash("sha256").update(String(value)).digest("hex");
}
function normalizeCode(value) {
  const code = String(value || "").trim().toUpperCase().replace(/\s+/g, "");
  if (!/^[A-Z0-9_-]{6,32}$/.test(code)) throw new TypeError("invalid activation code");
  return code;
}
function expiryMillis(planId, baseMillis = Date.now()) {
  const plan = PLAN[planId];
  if (!plan) throw new TypeError("invalid plan");
  return baseMillis + plan.durationDays * DAY_MS;
}
function decideTransition(currentStatus, approve) {
  const wanted = approve ? "APPROVED" : "REJECTED";
  if (currentStatus === wanted) return { status: wanted, idempotent: true };
  if (currentStatus !== "PENDING") throw new Error("request already decided");
  return { status: wanted, idempotent: false };
}
function isProActive(profile, nowMillis) {
  if (!profile) return false;
  const trialEnds = profile.trialEndsAtMillis;
  const proExpires = profile.proExpiresAtMillis;
  return (Number.isFinite(trialEnds) && trialEnds > nowMillis) ||
    (profile.subscriptionStatus === "ACTIVE" && Number.isFinite(proExpires) && proExpires > nowMillis);
}

module.exports = { DAY_MS, PLAN, hash, normalizeCode, expiryMillis, decideTransition, isProActive };
