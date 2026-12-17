"use strict";

const crypto = require("node:crypto");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp, FieldValue } = require("firebase-admin/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const { hash: hashValue, normalizeCode: normalizeActivationCode, expiryMillis, decideTransition } = require("./domain");

initializeApp();
const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-ostoradz-94d9161e-421d-471e-8869-877d615228cf";
const db = getFirestore(undefined, DATABASE_ID);
const DAYS = 24 * 60 * 60 * 1000;
const PLAN = Object.freeze({ TERM: { amount: 1200, durationDays: 120 }, ANNUAL: { amount: 2500, durationDays: 365 }, TENURE_PRO: { amount: 3200, durationDays: 365 } });
const PAYMENT_METHODS = new Set(["BARIDIMOB", "CCP"]);
const CALL_OPTIONS = { region: "us-central1", enforceAppCheck: true };

const hash = hashValue;
function fail(code, message) {
  throw new HttpsError(code, message);
}
function requireUid(request) {
  const uid = request.auth && request.auth.uid;
  if (!uid) fail("unauthenticated", "يلزم تسجيل الدخول لإتمام العملية.");
  return uid;
}
function requireAdmin(request) {
  const uid = requireUid(request);
  if (request.auth.token.admin !== true) fail("permission-denied", "هذه العملية مخصصة لمشرف مخوّل.");
  return uid;
}
function stringValue(value, field, max, min = 0) {
  if (typeof value !== "string") fail("invalid-argument", `قيمة ${field} غير صالحة.`);
  const clean = value.trim();
  if (clean.length < min || clean.length > max) fail("invalid-argument", `قيمة ${field} غير صالحة.`);
  return clean;
}
function normalizeCode(value) {
  try { return normalizeActivationCode(value); } catch (_) { fail("invalid-argument", "صيغة رمز التفعيل غير صالحة."); }
}
function planExpiry(planId, base = Date.now()) {
  try { return Timestamp.fromMillis(expiryMillis(planId, base)); } catch (_) { fail("invalid-argument", "الباقة المختارة غير صالحة."); }
}
function requestRef(uid) {
  return db.collection("users").doc(uid);
}
function accountDeletionRef(uid) {
  // The document key is a one-way hash so the tombstone does not store the raw Auth UID.
  return db.collection("account_deletions").doc(hash(uid));
}
function rejectIfDeleting(snapshot) {
  if (snapshot.exists) fail("failed-precondition", "الحساب قيد الحذف أو حُذف؛ لا يمكن متابعة هذه العملية.");
}
async function ensureProfile(uid, displayName = "") {
  const ref = requestRef(uid);
  await db.runTransaction(async (tx) => {
    const deletion = await tx.get(accountDeletionRef(uid));
    rejectIfDeleting(deletion);
    const snap = await tx.get(ref);
    const now = Timestamp.now();
    if (!snap.exists) {
      const safeName = String(displayName || "").trim().slice(0, 100) || "أستاذ الرياضيات";
      tx.create(ref, {
        userId: uid,
        fullName: safeName,
        wilaya: "الجزائر وسط",
        schoolName: "متوسطة نموذجية",
        academicYear: "2026 / 2027",
        taughtLevels: ["1AM", "2AM", "3AM", "4AM"],
        completedResources: [],
        tenureChecklist: [],
        subscriptionStatus: "TRIAL",
        subscriptionPlan: "NONE",
        trialEndsAt: Timestamp.fromMillis(now.toMillis() + 7 * DAYS),
        proExpiresAt: null,
        createdAt: now,
        updatedAt: now,
      });
      return;
    }
    const data = snap.data();
    const patch = { updatedAt: now };
    if (!data.trialEndsAt) {
      const created = data.createdAt && typeof data.createdAt.toMillis === "function" ? data.createdAt : now;
      patch.trialEndsAt = Timestamp.fromMillis(created.toMillis() + 7 * DAYS);
    }
    if (data.subscriptionStatus === "ACTIVE" && !data.proExpiresAt) {
      const updated = data.updatedAt && typeof data.updatedAt.toMillis === "function" ? data.updatedAt.toMillis() : now.toMillis();
      patch.proExpiresAt = planExpiry(data.subscriptionPlan, updated);
    }
    if (!data.userId) patch.userId = uid;
    if (Object.keys(patch).length > 1 || !data.trialEndsAt || !data.userId) tx.update(ref, patch);
  });
  return ref;
}
function isActive(profile, now = Timestamp.now()) {
  if (!profile) return false;
  if (profile.trialEndsAt && profile.trialEndsAt.toMillis() > now.toMillis()) return true;
  return profile.subscriptionStatus === "ACTIVE" && profile.proExpiresAt && profile.proExpiresAt.toMillis() > now.toMillis();
}
function writeAudit(tx, action, objectType, objectId, status, planId = "") {
  const id = hash(`${action}|${objectType}|${objectId}|${status}`);
  tx.create(db.collection("audit_logs").doc(id), {
    action,
    objectType,
    objectRef: hash(objectId),
    status,
    planId,
    createdAt: Timestamp.now(),
    expiresAt: Timestamp.fromMillis(Date.now() + 400 * DAYS),
  });
}

exports.ensureMyProfile = onCall(CALL_OPTIONS, async (request) => {
  const uid = requireUid(request);
  const user = await getAuth().getUser(uid);
  const profileRef = await ensureProfile(uid, user.displayName || "");
  const snap = await profileRef.get();
  const profile = snap.data();
  return {
    userId: uid,
    isAdmin: request.auth.token.admin === true,
    subscriptionStatus: profile.subscriptionStatus || "FREE",
    subscriptionPlan: profile.subscriptionPlan || "NONE",
    trialEndsAtMillis: profile.trialEndsAt ? profile.trialEndsAt.toMillis() : null,
    proExpiresAtMillis: profile.proExpiresAt ? profile.proExpiresAt.toMillis() : null,
    hasProAccess: request.auth.token.admin === true || isActive(profile),
  };
});

exports.assertMyProAccess = onCall(CALL_OPTIONS, async (request) => {
  const uid = requireUid(request);
  const profileRef = await ensureProfile(uid, request.auth.token.name || "");
  const snap = await profileRef.get();
  const profile = snap.data();
  const allowed = request.auth.token.admin === true || isActive(profile);
  if (!allowed) fail("permission-denied", "انتهت الفترة التجريبية؛ يلزم تفعيل Pro لاستخدام هذه الميزة.");
  return { hasProAccess: true, subscriptionPlan: profile.subscriptionPlan || "NONE" };
});

exports.submitPaymentRequest = onCall(CALL_OPTIONS, async (request) => {
  const uid = requireUid(request);
  const planId = stringValue(request.data && request.data.planId, "plan", 24);
  const plan = PLAN[planId];
  if (!plan) fail("invalid-argument", "الباقة المختارة غير صالحة.");
  const method = stringValue(request.data && request.data.paymentMethod, "paymentMethod", 16);
  if (!PAYMENT_METHODS.has(method)) fail("invalid-argument", "طريقة الدفع غير صالحة.");
  const receiptRef = stringValue(request.data && request.data.receiptRef, "receiptRef", 60, 4);
  const payerName = stringValue(request.data && request.data.payerName, "payerName", 100, 2);
  const note = stringValue(request.data && request.data.note || "", "note", 400);
  const profileRef = await ensureProfile(uid, request.auth.token.name || payerName);
  const profileSnap = await profileRef.get();
  const teacherName = stringValue(profileSnap.get("fullName") || payerName, "teacherName", 100, 1);
  const teacherEmail = stringValue(request.auth.token.email || "", "teacherEmail", 160);
  const requestId = hash(`${uid}|${method}|${receiptRef.toUpperCase()}`).slice(0, 40);
  const docRef = db.collection("subscription_requests").doc(requestId);
  const receiptKeyRef = db.collection("payment_receipt_keys").doc(hash(`${method}|${receiptRef.toUpperCase()}`));
  const result = await db.runTransaction(async (tx) => {
    const [existingRequest, receiptKey, profile, deletion] = await Promise.all([
      tx.get(docRef), tx.get(receiptKeyRef), tx.get(profileRef), tx.get(accountDeletionRef(uid)),
    ]);
    rejectIfDeleting(deletion);
    if (existingRequest.exists) {
      const previous = existingRequest.data();
      if (previous.userId !== uid) fail("already-exists", "تعذر استخدام مرجع الدفع هذا مرة أخرى.");
      if (previous.status === "REJECTED") fail("already-exists", "سبق رفض هذا المرجع؛ تواصل مع الدعم قبل إعادة الإرسال.");
      return { requestId, status: previous.status, reused: true };
    }
    if (receiptKey.exists) fail("already-exists", "تم تسجيل مرجع الدفع هذا من قبل.");
    if (!profile.exists) fail("failed-precondition", "تعذر تهيئة ملف الحساب. أعد المحاولة.");
    const old = profile.data();
    const now = Timestamp.now();
    tx.create(docRef, {
      userId: uid,
      teacherName,
      teacherEmail,
      planId,
      amountDzd: plan.amount,
      paymentMethod: method,
      receiptRef,
      payerName,
      note,
      status: "PENDING",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    });
    tx.create(receiptKeyRef, { userId: uid, requestId, createdAt: now });
    if (!isActive(old) || old.subscriptionStatus !== "ACTIVE") {
      tx.update(profileRef, { subscriptionStatus: "PENDING", subscriptionPlan: planId, updatedAt: now });
    }
    writeAudit(tx, "payment_submitted", "subscription_request", requestId, "PENDING", planId);
    return { requestId, status: "PENDING", reused: false };
  });
  return result;
});

exports.reviewSubscriptionRequest = onCall(CALL_OPTIONS, async (request) => {
  requireAdmin(request);
  const requestId = stringValue(request.data && request.data.requestId, "requestId", 128, 1);
  const approve = request.data && request.data.approve;
  if (typeof approve !== "boolean") fail("invalid-argument", "قرار المراجعة غير صالح.");
  const adminNote = stringValue(request.data && request.data.adminNote || "", "adminNote", 300);
  const reqRef = db.collection("subscription_requests").doc(requestId);
  const outcome = await db.runTransaction(async (tx) => {
    const reqSnap = await tx.get(reqRef);
    if (!reqSnap.exists) fail("not-found", "طلب الاشتراك غير موجود.");
    const item = reqSnap.data();
    let transition;
    try { transition = decideTransition(item.status, approve); }
    catch (_) { fail("failed-precondition", "سبق حسم هذا الطلب ولا يمكن تغيير القرار."); }
    const wanted = transition.status;
    if (transition.idempotent) return transition;
    const profileRef = requestRef(item.userId);
    const [profileSnap, deletion] = await Promise.all([
      tx.get(profileRef), tx.get(accountDeletionRef(item.userId)),
    ]);
    rejectIfDeleting(deletion);
    if (!profileSnap.exists) fail("failed-precondition", "ملف صاحب الطلب غير موجود.");
    const profile = profileSnap.data();
    const now = Timestamp.now();
    tx.update(reqRef, { status: wanted, adminNote, updatedAt: now, reviewedBy: request.auth.uid });
    if (approve) {
      const oldExpiry = profile.proExpiresAt && profile.proExpiresAt.toMillis() > now.toMillis() ? profile.proExpiresAt.toMillis() : now.toMillis();
      tx.update(profileRef, {
        subscriptionStatus: "ACTIVE",
        subscriptionPlan: item.planId,
        proExpiresAt: planExpiry(item.planId, oldExpiry),
        updatedAt: now,
      });
    } else if (profile.subscriptionStatus === "PENDING") {
      const stillActive = profile.proExpiresAt && profile.proExpiresAt.toMillis() > now.toMillis();
      tx.update(profileRef, {
        subscriptionStatus: stillActive ? "ACTIVE" : (profile.trialEndsAt && profile.trialEndsAt.toMillis() > now.toMillis() ? "TRIAL" : "FREE"),
        subscriptionPlan: stillActive ? profile.subscriptionPlan : "NONE",
        updatedAt: now,
      });
    }
    writeAudit(tx, "payment_reviewed", "subscription_request", requestId, wanted, item.planId);
    return { status: wanted, idempotent: false };
  });
  return outcome;
});

exports.redeemActivationCode = onCall(CALL_OPTIONS, async (request) => {
  const uid = requireUid(request);
  const code = normalizeCode(request.data && request.data.code);
  const profileRef = await ensureProfile(uid, request.auth.token.name || "");
  const codeRef = db.collection("activation_codes").doc(code);
  const outcome = await db.runTransaction(async (tx) => {
    const [codeSnap, profileSnap, deletion] = await Promise.all([
      tx.get(codeRef), tx.get(profileRef), tx.get(accountDeletionRef(uid)),
    ]);
    rejectIfDeleting(deletion);
    if (!codeSnap.exists) fail("not-found", "رمز التفعيل غير صحيح.");
    if (codeSnap.get("redeemed") === true) {
      if (codeSnap.get("redeemedByUid") === uid) return { planId: codeSnap.get("planId"), alreadyRedeemed: true };
      fail("already-exists", "سبق استخدام رمز التفعيل هذا.");
    }
    const planId = codeSnap.get("planId");
    if (!PLAN[planId]) fail("failed-precondition", "الباقة المرتبطة بالرمز غير صالحة.");
    if (!profileSnap.exists) fail("failed-precondition", "تعذر تهيئة ملف الحساب.");
    const now = Timestamp.now();
    const profile = profileSnap.data();
    const base = profile.proExpiresAt && profile.proExpiresAt.toMillis() > now.toMillis() ? profile.proExpiresAt.toMillis() : now.toMillis();
    tx.update(codeRef, { redeemed: true, redeemedByUid: uid, redeemedByName: String(profile.fullName || "").slice(0, 100), redeemedByEmail: String(request.auth.token.email || "").slice(0, 160), redeemedAt: now, updatedAt: now });
    tx.update(profileRef, { subscriptionStatus: "ACTIVE", subscriptionPlan: planId, activatedCode: code, proExpiresAt: planExpiry(planId, base), updatedAt: now });
    writeAudit(tx, "activation_redeemed", "activation_code", code, "REDEEMED", planId);
    return { planId, alreadyRedeemed: false };
  });
  return outcome;
});

exports.createActivationCode = onCall(CALL_OPTIONS, async (request) => {
  requireAdmin(request);
  const planId = stringValue(request.data && request.data.planId, "plan", 24);
  if (!PLAN[planId]) fail("invalid-argument", "الباقة المختارة غير صالحة.");
  const note = stringValue(request.data && request.data.note || "", "note", 200);
  const prefix = planId === "TERM" ? "OST-TRM" : planId === "ANNUAL" ? "OST-ANN" : "OST-TNR";
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const chars = Array.from({ length: 10 }, () => alphabet[crypto.randomInt(alphabet.length)]).join("");
  const code = `${prefix}-${chars}`;
  const codeRef = db.collection("activation_codes").doc(code);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(codeRef);
    if (snap.exists) fail("aborted", "تعذر توليد رمز فريد؛ حاول مجدداً.");
    const now = Timestamp.now();
    tx.create(codeRef, { code, planId, redeemed: false, redeemedByUid: "", redeemedByName: "", redeemedByEmail: "", note, createdBy: request.auth.uid, createdAt: now, updatedAt: now });
    writeAudit(tx, "activation_created", "activation_code", code, "CREATED", planId);
  });
  return { code };
});

exports.deleteActivationCode = onCall(CALL_OPTIONS, async (request) => {
  requireAdmin(request);
  const code = normalizeCode(request.data && request.data.code);
  const ref = db.collection("activation_codes").doc(code);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) return;
    if (snap.get("redeemed") === true) fail("failed-precondition", "لا يمكن حذف رمز مستخدم؛ سيُحتفظ به كسجل منعاً لإعادة استخدامه.");
    tx.delete(ref);
    writeAudit(tx, "activation_deleted", "activation_code", code, "DELETED", snap.get("planId") || "");
  });
  return { deleted: true };
});

exports.savePaymentConfig = onCall(CALL_OPTIONS, async (request) => {
  requireAdmin(request);
  const accountHolder = stringValue(request.data && request.data.accountHolder, "accountHolder", 120, 1);
  const ccpAccount = stringValue(request.data && request.data.ccpAccount || "", "ccpAccount", 60);
  const baridiMobRip = stringValue(request.data && request.data.baridiMobRip || "", "baridiMobRip", 60);
  const supportContact = stringValue(request.data && request.data.supportContact || "", "supportContact", 160);
  await db.collection("app_settings").doc("payment_config").set({ accountHolder, ccpAccount, baridiMobRip, supportContact, updatedAt: Timestamp.now() });
  return { saved: true };
});


async function mutateQueryInPages(query, mutate) {
  while (true) {
    const page = await query.limit(400).get();
    if (page.empty) break;
    const batch = db.batch();
    page.docs.forEach((doc) => mutate(batch, doc));
    await batch.commit();
    if (page.size < 400) break;
  }
}

exports.deleteMyAccount = onCall(CALL_OPTIONS, async (request) => {
  const uid = requireUid(request);
  const authTime = Number(request.auth.token.auth_time || 0) * 1000;
  if (!authTime || Date.now() - authTime > 5 * 60 * 1000) fail("failed-precondition", "لأمانك، أعد تسجيل الدخول ثم أعد محاولة حذف الحساب.");
  const deletionRef = accountDeletionRef(uid);
  const existingDeletion = await deletionRef.get();
  if (existingDeletion.get("stage") !== "firestore_cleaned" && existingDeletion.get("stage") !== "cleaned") {
    const now = Timestamp.now();
    // Mark first, before reading/deleting profile data, to fence concurrent user transactions.
    await deletionRef.set({ stage: "requested", requestedAt: now }, { merge: true });
    const profileRef = requestRef(uid);
    const profileSnap = await profileRef.get();
    if (profileSnap.exists) {
      // Firestore rules use this server-only field to block direct client writes immediately.
      await profileRef.update({ deletionRequestedAt: now, updatedAt: now });
    }

    // Delete every owned subcollection recursively, including orphaned children if the root is absent.
    await db.recursiveDelete(profileRef);
    await mutateQueryInPages(db.collection("subscription_requests").where("userId", "==", uid), (batch, doc) => batch.delete(doc.ref));
    await mutateQueryInPages(db.collection("payment_receipt_keys").where("userId", "==", uid), (batch, doc) => batch.delete(doc.ref));
    await mutateQueryInPages(db.collection("activation_codes").where("redeemedByUid", "==", uid), (batch, doc) => batch.update(doc.ref, { redeemedByUid: "", redeemedByName: "", redeemedByEmail: "", updatedAt: Timestamp.now() }));
    const auditRef = db.collection("audit_logs").doc(hash(`account_deleted|${uid}`));
    await auditRef.set({ action: "account_deleted", objectType: "account", objectRef: hash(uid), status: "COMPLETED", createdAt: Timestamp.now(), expiresAt: Timestamp.fromMillis(Date.now() + 400 * DAYS) });
    await deletionRef.set({ stage: "firestore_cleaned", firestoreCleanedAt: Timestamp.now() }, { merge: true });
  }
  try {
    await getAuth().deleteUser(uid);
  } catch (error) {
    if (error.code !== "auth/user-not-found") {
      logger.error("Auth identity deletion failed after Firestore cleanup", { code: error.code || "unknown" });
      fail("internal", "حُذفت بيانات Firestore لكن تعذّر حذف هوية الدخول الآن. سجّل الدخول مجدداً وحاول إعادة الحذف.");
    }
  }
  // Keep a hashed tombstone for seven days after Auth deletion to fence still-valid ID tokens.
  // If deleting the Auth identity fails, the marker has no expiry and blocks account recreation.
  await deletionRef.set({ stage: "cleaned", cleanedAt: Timestamp.now(), expiresAt: Timestamp.fromMillis(Date.now() + 7 * DAYS) }, { merge: true });
  return { deleted: true };
});

exports.purgeExpiredPersonalRecords = onSchedule({ schedule: "every day 03:20", timeZone: "Etc/UTC", region: "us-central1" }, async () => {
  const cutoff = Timestamp.fromMillis(Date.now() - 365 * DAYS);
  let deleted = 0;
  while (true) {
    const page = await db.collection("subscription_requests").where("createdAt", "<", cutoff).orderBy("createdAt").limit(400).get();
    if (page.empty) break;
    const batch = db.batch();
    page.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    for (const doc of page.docs) {
      await mutateQueryInPages(db.collection("payment_receipt_keys").where("requestId", "==", doc.id), (keyBatch, key) => keyBatch.delete(key.ref));
    }
    deleted += page.size;
    if (page.size < 400) break;
  }
  let deletedAuditEvents = 0;
  while (true) {
    const oldAudit = await db.collection("audit_logs").where("expiresAt", "<", Timestamp.now()).limit(400).get();
    if (oldAudit.empty) break;
    const batch = db.batch();
    oldAudit.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    deletedAuditEvents += oldAudit.size;
    if (oldAudit.size < 400) break;
  }
  let deletedDeletionMarkers = 0;
  while (true) {
    // Only successfully deleted accounts have expiresAt; in-progress deletion locks remain.
    const expiredDeletionMarkers = await db.collection("account_deletions")
      .where("expiresAt", "<", Timestamp.now())
      .limit(400)
      .get();
    if (expiredDeletionMarkers.empty) break;
    const batch = db.batch();
    expiredDeletionMarkers.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    deletedDeletionMarkers += expiredDeletionMarkers.size;
    if (expiredDeletionMarkers.size < 400) break;
  }
  logger.info("Personal-record retention sweep completed", { deletedRequests: deleted, deletedAuditEvents, deletedDeletionMarkers, retentionDays: 365 });
});

exports.__testing = { hash, normalizeCode, planExpiry, isActive, PLAN };
