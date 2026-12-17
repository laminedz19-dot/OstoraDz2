const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const assert = require("node:assert/strict");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "teacher_alice_01";
const BOB_UID = "teacher_bob_02";
const ADMIN_UID = "admin_owner_01";
const SPOOFED_ADMIN_EMAIL = "admin@example.com";
const future = (days = 10) => new Date(Date.now() + days * 24 * 60 * 60 * 1000);
const past = (days = 10) => new Date(Date.now() - days * 24 * 60 * 60 * 1000);

function validProfile(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    fullName: "الأستاذ محمد أمين",
    wilaya: "الجزائر شرق",
    schoolName: "متوسطة الشهيد العربي بن مهيدي",
    academicYear: "2026 / 2027",
    taughtLevels: ["1AM", "4AM"],
    completedResources: [],
    tenureChecklist: [],
    subscriptionStatus: "FREE",
    subscriptionPlan: "NONE",
    activatedCode: "",
    trialEndsAt: past(),
    proExpiresAt: null,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLessonNote(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    level: "4AM",
    term: "T1",
    domain: "أنشطة عددية",
    sequenceTitle: "المقطع 01: الأعداد الطبيعية والأعداد الناطقة",
    resourceTitle: "حساب القاسم المشترك الأكبر PGCD",
    templateStyle: "STANDARD",
    durationMinutes: 60,
    targetCompetency: "يتعرف على خوارزمية إقليدس",
    warmUpStage: "تذكير بالقواسم",
    discoveryStage: "نشاط 03 ص 11",
    summaryStage: "آخر باقٍ غير معدوم هو القاسم المشترك الأكبر.",
    applicationStage: "احسب PGCD(1053 ; 325).",
    pedagogicalNotes: "تنظيم خطوات القسمة الإقليدية.",
    createdAt: now,
    updatedAt: now,
  };
}

function validAssessment(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    title: "فرض الفصل الأول",
    docType: "TEST",
    level: "4AM",
    term: "T1",
    durationLabel: "1 ساعة",
    totalPoints: 10,
    exercises: [{ title: "التمرين الأول", points: 10, statement: "احسب 2+2", solution: "4" }],
    createdAt: now,
    updatedAt: now,
  };
}

async function seed(pathValues) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const [path, value] of pathValues) await db.doc(path).set(value);
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  const [host, portText] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host, port: Number(portText) },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("default deny: unauthenticated access to profiles, settings, payment and private logs", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("subscription_requests").get());
  await assertFails(db.collection("app_settings").doc("payment_config").get());
  await assertFails(db.collection("audit_logs").get());
});

test("admin authority comes only from the trusted custom claim", async () => {
  await seed([[`subscription_requests/request_1`, { userId: ALICE_UID, status: "PENDING" }]]);
  const emailSpoof = testEnv.authenticatedContext("spoof_uid", { email: SPOOFED_ADMIN_EMAIL, email_verified: true }).firestore();
  const claimedAdmin = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  await assertFails(emailSpoof.collection("subscription_requests").get());
  await assertFails(emailSpoof.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(claimedAdmin.collection("subscription_requests").get());
  await assertFails(claimedAdmin.collection("users").doc(ALICE_UID).get());
});

test("profile creation, deletion and entitlement mutation are server-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await seed([[`users/${ALICE_UID}`, validProfile(ALICE_UID)]]);
  const ref = alice.collection("users").doc(ALICE_UID);
  await assertSucceeds(ref.update({ fullName: "الأستاذ أمين", updatedAt: past(1) }));
  await assertSucceeds(ref.update({ completedResources: ["4AM:T1:PGCD"], updatedAt: past(1) }));
  await assertFails(ref.update({ subscriptionStatus: "ACTIVE", subscriptionPlan: "ANNUAL", updatedAt: past(1) }));
  await assertFails(ref.update({ proExpiresAt: future(365), updatedAt: past(1) }));
  await assertFails(ref.update({ trialEndsAt: future(365), updatedAt: past(1) }));
  await assertFails(ref.delete());
});

test("account deletion marker and missing profile block direct client access to private subcollections", async () => {
  const uid = "teacher_deleting_05";
  const alice = testEnv.authenticatedContext(uid).firestore();
  const log = {
    userId: uid,
    classGroup: "4AM1",
    level: "4AM",
    sessionDate: "2026-12-15",
    activityType: "LESSON",
    lessonTitle: "مراجعة عامة",
    homeworkNote: "",
    observation: "",
    createdAt: past(1),
    updatedAt: past(1),
  };
  await seed([
    [`users/${uid}`, validProfile(uid, { deletionRequestedAt: past(1) })],
    [`users/${uid}/pedagogical_logs/existing`, log],
  ]);
  const logs = alice.collection("users").doc(uid).collection("pedagogical_logs");
  await assertFails(alice.collection("users").doc(uid).get());
  await assertFails(logs.doc("existing").get());
  await assertFails(logs.doc("new").set(log));

  await testEnv.clearFirestore();
  await seed([[`users/${uid}/pedagogical_logs/orphan`, log]]);
  await assertFails(logs.doc("after_profile_removal").set(log));
  await assertFails(logs.doc("orphan").get());
});

test("Pro data writes require a live server timestamp; reads and delete remain owner-accessible", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await seed([
    [`users/${ALICE_UID}`, validProfile(ALICE_UID, { subscriptionStatus: "ACTIVE", subscriptionPlan: "ANNUAL", proExpiresAt: future(10) })],
    [`users/${BOB_UID}`, validProfile(BOB_UID, { subscriptionStatus: "ACTIVE", subscriptionPlan: "ANNUAL", proExpiresAt: past(1) })],
    [`users/${ALICE_UID}/lesson_notes/note_1`, validLessonNote(ALICE_UID)],
  ]);
  const aliceNotes = alice.collection("users").doc(ALICE_UID).collection("lesson_notes");
  const bobNotes = bob.collection("users").doc(BOB_UID).collection("lesson_notes");
  await assertSucceeds(aliceNotes.doc("note_2").set(validLessonNote(ALICE_UID)));
  await assertSucceeds(aliceNotes.doc("note_2").update({ resourceTitle: "مورد معدل", updatedAt: past(1) }));
  await assertSucceeds(aliceNotes.doc("note_1").get());
  await assertFails(aliceNotes.doc("note_1").get().then(() => bob.collection("users").doc(ALICE_UID).collection("lesson_notes").get()));
  await assertFails(bobNotes.doc("note_expired").set(validLessonNote(BOB_UID)));
  await assertFails(bobNotes.doc("note_bad").set({ ...validLessonNote(BOB_UID), userId: ALICE_UID }));
  await assertSucceeds(bobNotes.doc("old_note").delete());
});

test("trial access expires at the timestamp boundary; pending status is not an entitlement", async () => {
  const trialUid = "teacher_trial_03";
  const pendingUid = "teacher_pending_04";
  const trial = testEnv.authenticatedContext(trialUid).firestore();
  const pending = testEnv.authenticatedContext(pendingUid).firestore();
  await seed([
    [`users/${trialUid}`, validProfile(trialUid, { subscriptionStatus: "TRIAL", trialEndsAt: future(2) })],
    [`users/${pendingUid}`, validProfile(pendingUid, { subscriptionStatus: "PENDING", subscriptionPlan: "ANNUAL", trialEndsAt: past(1) })],
  ]);
  await assertSucceeds(trial.collection("users").doc(trialUid).collection("assessments").doc("a1").set(validAssessment(trialUid)));
  await assertFails(pending.collection("users").doc(pendingUid).collection("assessments").doc("a1").set(validAssessment(pendingUid)));
});

test("paid writes are denied to admins without ownership, while entitlement still cannot be client-forged", async () => {
  const admin = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  await seed([[`users/${ALICE_UID}`, validProfile(ALICE_UID, { trialEndsAt: future(3) })]]);
  const req = admin.collection("users").doc(ALICE_UID).collection("assessments");
  await assertFails(req.doc("admin_write").set(validAssessment(ALICE_UID)));
  await assertFails(admin.collection("users").doc(ALICE_UID).update({ subscriptionStatus: "ACTIVE", subscriptionPlan: "ANNUAL", updatedAt: past(1) }));
});

test("payments, activation, settings writes and audit records are server-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const request = { userId: ALICE_UID, teacherName: "أمين", teacherEmail: "alice@example.com", planId: "ANNUAL", amountDzd: 2500, paymentMethod: "CCP", receiptRef: "CCP-98765", payerName: "أمين", note: "", status: "PENDING", adminNote: "", createdAt: past(1), updatedAt: past(1) };
  await assertFails(alice.collection("subscription_requests").doc("r1").set(request));
  await assertFails(admin.collection("subscription_requests").doc("r1").update({ status: "APPROVED" }));
  await assertFails(admin.collection("activation_codes").doc("OST-ANN-123456").set({ code: "OST-ANN-123456" }));
  await assertFails(alice.collection("activation_codes").doc("OST-ANN-123456").get());
  await assertFails(admin.collection("app_settings").doc("payment_config").set({ accountHolder: "Admin" }));
  await assertFails(admin.collection("audit_logs").get());
  await assertSucceeds(alice.collection("app_settings").doc("payment_config").get());
});

test("owner-private subcollections remain isolated across teachers", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await seed([
    [`users/${ALICE_UID}`, validProfile(ALICE_UID)],
    [`users/${ALICE_UID}/student_grades/grade_1`, { userId: ALICE_UID, studentName: "تلميذ", classGroup: "4م1" }],
  ]);
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("student_grades").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("student_grades").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
});
