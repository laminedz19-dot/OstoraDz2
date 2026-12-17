"use strict";

// Run only from a trusted operator workstation with GOOGLE_APPLICATION_CREDENTIALS set.
// Usage: ADMIN_UID=<Firebase Auth UID> npm run grant-admin -- [--revoke]
const { initializeApp, applicationDefault } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");

(async () => {
  const uid = process.env.ADMIN_UID;
  if (!uid || !/^[A-Za-z0-9_-]{1,128}$/.test(uid)) {
    throw new Error("Set ADMIN_UID to the exact Firebase Auth UID; email is not an admin credential.");
  }
  initializeApp({ credential: applicationDefault() });
  const auth = getAuth();
  const user = await auth.getUser(uid);
  const claims = { ...(user.customClaims || {}) };
  if (process.argv.includes("--revoke")) delete claims.admin;
  else claims.admin = true;
  await auth.setCustomUserClaims(uid, claims);
  console.log(`Updated admin claim for UID ${uid}. The user must refresh the ID token (sign out/in or force-refresh).`);
})().catch((error) => {
  console.error(error.message || error);
  process.exitCode = 1;
});
