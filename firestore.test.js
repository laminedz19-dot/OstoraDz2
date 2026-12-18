const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "teacher_alice_01";
const BOB_UID = "teacher_bob_02";
const ADMIN_UID = "admin_owner_01";
const ADMIN_EMAIL = "laminedz.19@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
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
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLessonNote(uid, ts) {
  return {
    userId: uid,
    level: "4AM",
    term: "T1",
    domain: "أنشطة عددية",
    sequenceTitle: "المقطع 01: الأعداد الطبيعية والأعداد الناطقة",
    resourceTitle: "حساب القاسم المشترك الأكبر لعددين طبيعيين (PGCD)",
    templateStyle: "STANDARD",
    durationMinutes: 60,
    targetCompetency: "يتعرف على خوارزمية إقليدس ويحسب PGCD لعددين طبيعيين",
    warmUpStage: "تذكير بقواسم عدد طبيعي",
    discoveryStage: "نشاط 03 ص 11 من الكتاب المدرسي",
    summaryStage: "آخر باقٍ غير معدوم هو القاسم المشترك الأكبر.",
    applicationStage: "تطبيق: احسب PGCD(1053 ; 325).",
    pedagogicalNotes: "تنظيم خطوات القسمة الإقليدية.",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPaymentRequest(uid, ts) {
  return {
    userId: uid,
    teacherName: "الأستاذ محمد أمين",
    teacherEmail: "alice@example.com",
    planId: "ANNUAL",
    amountDzd: 2500,
    paymentMethod: "BARIDIMOB",
    receiptRef: "BM-2026-884920",
    payerName: "محمد أمين بن علي",
    note: "تحويل عبر بريدي موب اليوم",
    status: "PENDING",
    adminNote: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are blocked from profiles, notes, payments, and settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("subscription_requests").get());
  await assertFails(
    unauthDb.collection("subscription_requests").doc("req_1").set(validPaymentRequest(ALICE_UID, ts))
  );
  await assertFails(unauthDb.collection("app_settings").doc("payment_config").get());
});

test("TeacherProfile: owner cannot self-activate subscriptionStatus to ACTIVE", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Creating profile with ACTIVE status must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID, created),
      subscriptionStatus: "ACTIVE",
      subscriptionPlan: "ANNUAL",
    })
  );

  // Creating profile with FREE status succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Owner updating header info succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "الأستاذ أمين",
      schoolName: "متوسطة بن باديس",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner attempting to self-activate to ACTIVE must FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "ACTIVE",
      subscriptionPlan: "ANNUAL",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner setting status to PENDING when submitting payment succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "PENDING",
      subscriptionPlan: "ANNUAL",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("SubscriptionRequests: teacher creates PENDING request, cannot forge APPROVED or read others", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid PENDING request succeeds
  await assertSucceeds(
    aliceDb.collection("subscription_requests").doc("req_alice_1").set(validPaymentRequest(ALICE_UID, created))
  );

  // Filtered query matching rule succeeds
  await assertSucceeds(
    aliceDb.collection("subscription_requests").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered list query by regular user fails
  await assertFails(aliceDb.collection("subscription_requests").get());

  // Forging APPROVED status on create fails
  await assertFails(
    aliceDb.collection("subscription_requests").doc("req_fake").set({
      ...validPaymentRequest(ALICE_UID, created),
      status: "APPROVED",
    })
  );

  // Owner attempting to approve own request fails
  await assertFails(
    aliceDb.collection("subscription_requests").doc("req_alice_1").update({
      status: "APPROVED",
      adminNote: "hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read fails
  await assertFails(bobDb.collection("subscription_requests").doc("req_alice_1").get());
  await assertFails(bobDb.collection("subscription_requests").where("userId", "==", ALICE_UID).get());
});

test("Admin approval & PaymentConfig: verified admin succeeds; spoofed unverified admin fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb.collection("subscription_requests").doc("req_1").set(validPaymentRequest(ALICE_UID, created))
  );

  // Email spoofing test (email matches but email_verified is false) MUST FAIL
  await assertFails(spoofedAdminDb.collection("subscription_requests").get());
  await assertFails(
    spoofedAdminDb.collection("subscription_requests").doc("req_1").update({
      status: "APPROVED",
      adminNote: "spoofed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    spoofedAdminDb.collection("app_settings").doc("payment_config").set({
      accountHolder: "Spoof",
      ccpAccount: "0000",
      baridiMobRip: "00799999000000000000",
      supportContact: "spoof@example.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified Admin can list all requests, approve request, activate user profile, and save payment_config
  await assertSucceeds(verifiedAdminDb.collection("subscription_requests").get());
  await assertSucceeds(
    verifiedAdminDb.collection("subscription_requests").doc("req_1").update({
      status: "APPROVED",
      adminNote: "تم التحقق من وصل بريدي موب وتفعيل الاشتراك السنوي",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "ACTIVE",
      subscriptionPlan: "ANNUAL",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("app_settings").doc("payment_config").set({
      accountHolder: "إدارة منصة OstoraDz",
      ccpAccount: "0024589120 مفتاح 44",
      baridiMobRip: "00799999002458912044",
      supportContact: "laminedz.19@gmail.com",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Regular authenticated teacher can read payment_config, cannot write it
  await assertSucceeds(aliceDb.collection("app_settings").doc("payment_config").get());
  await assertFails(
    aliceDb.collection("app_settings").doc("payment_config").set({
      accountHolder: "Hacker",
      ccpAccount: "111",
      baridiMobRip: "00799999001111111111",
      supportContact: "bad@example.com",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("LessonNotes remain strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const notesRef = aliceDb.collection("users").doc(ALICE_UID).collection("lesson_notes");
  await assertSucceeds(notesRef.doc("note_1").set(validLessonNote(ALICE_UID, created)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lesson_notes").get());
});

test("StudentGrades: owner CRUD succeeds, scores > 20 fail, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);

  const gradesRef = aliceDb.collection("users").doc(ALICE_UID).collection("student_grades");
  const validGrade = {
    userId: ALICE_UID,
    classGroup: "4م1",
    level: "4AM",
    term: "T1",
    studentName: "بن علي ياسين",
    continuousEval: 15.5,
    testScore: 14.0,
    examScore: 16.5,
    observation: "تلميذ مجتهد ومشارك",
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(gradesRef.doc("grade_1").set(validGrade));
  await assertSucceeds(
    gradesRef.doc("grade_1").update({
      examScore: 17.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Out-of-bounds score must fail
  await assertFails(
    gradesRef.doc("grade_bad").set({ ...validGrade, examScore: 25.0 })
  );
  // Cross-user and unauthenticated reads must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("student_grades").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("student_grades").get());
});

test("TimetableSlots: owner CRUD succeeds, invalid dayOfWeek fails, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const slotsRef = aliceDb.collection("users").doc(ALICE_UID).collection("timetable_slots");
  const validSlot = {
    userId: ALICE_UID,
    dayOfWeek: 0,
    startTime: "08:00",
    endTime: "09:00",
    classGroup: "4م1",
    level: "4AM",
    room: "قاعة 04",
    linkedNoteId: "note_1",
    linkedNoteTitle: "حساب القاسم المشترك الأكبر PGCD",
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(slotsRef.doc("slot_1").set(validSlot));
  await assertSucceeds(
    slotsRef.doc("slot_1").update({
      room: "مخبر 02",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Day out of Algerian Sun-Thu range (0..4) fails
  await assertFails(slotsRef.doc("slot_bad").set({ ...validSlot, dayOfWeek: 6 }));
  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("timetable_slots").get());
});

test("AttendanceRecords: owner CRUD succeeds, invalid counts fail, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const attRef = aliceDb.collection("users").doc(ALICE_UID).collection("attendance_records");
  const validRec = {
    userId: ALICE_UID,
    classGroup: "4م1",
    level: "4AM",
    term: "T1",
    studentName: "بن علي ياسين",
    absencesCount: 1,
    latesCount: 2,
    participationPoints: 16,
    behaviorScore: 18,
    lastSessionDate: "2026-12-04",
    note: "مشارك ومنضبط",
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(attRef.doc("att_1").set(validRec));
  await assertSucceeds(
    attRef.doc("att_1").update({
      participationPoints: 18,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Out-of-bounds participationPoints > 20 must fail
  await assertFails(attRef.doc("att_bad").set({ ...validRec, participationPoints: 25 }));
  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("attendance_records").get());
});

test("ActivationCodes & TRIAL: new TRIAL succeeds, atomic code redemption succeeds once, spoofing fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  // New teacher creating profile with TRIAL status succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID, created),
      subscriptionStatus: "TRIAL",
      subscriptionPlan: "NONE",
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validProfile(BOB_UID, created),
      subscriptionStatus: "TRIAL",
      subscriptionPlan: "NONE",
    })
  );

  const codeId = "OST-ANN-7K4M9P";
  const codeDoc = {
    code: codeId,
    planId: "ANNUAL",
    durationDays: 365,
    disabled: false,
    redeemed: false,
    redeemedByUid: "",
    redeemedByName: "",
    redeemedByEmail: "",
    note: "دفعة ولاية الجزائر",
    createdBy: ADMIN_UID,
    createdAt: created,
    updatedAt: created,
  };

  // Non-admin cannot create or list activation codes
  await assertFails(aliceDb.collection("activation_codes").doc(codeId).set({ ...codeDoc, createdBy: ALICE_UID }));
  await assertFails(aliceDb.collection("activation_codes").get());

  // Verified admin creates activation code & lists codes
  await assertSucceeds(verifiedAdminDb.collection("activation_codes").doc(codeId).set(codeDoc));
  await assertSucceeds(verifiedAdminDb.collection("activation_codes").get());

  // Admin disables code -> Alice cannot redeem disabled code -> Admin re-enables it
  await assertSucceeds(
    verifiedAdminDb.collection("activation_codes").doc(codeId).update({
      disabled: true,
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  const disabledBatch = aliceDb.batch();
  disabledBatch.update(aliceDb.collection("activation_codes").doc(codeId), {
    redeemed: true,
    redeemedByUid: ALICE_UID,
    redeemedByName: "الأستاذ محمد أمين",
    redeemedByEmail: "alice@example.com",
    redeemedAt: new Date(Date.now() - 2200),
    updatedAt: new Date(Date.now() - 2200),
  });
  disabledBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    subscriptionStatus: "ACTIVE",
    subscriptionPlan: "ANNUAL",
    activatedCode: codeId,
    activatedAt: new Date(Date.now() - 2200),
    expiresAt: new Date(Date.now() + 365 * 86400 * 1000),
    updatedAt: new Date(Date.now() - 2200),
  });
  await assertFails(disabledBatch.commit());

  await assertSucceeds(
    verifiedAdminDb.collection("activation_codes").doc(codeId).update({
      disabled: false,
      updatedAt: new Date(Date.now() - 2100),
    })
  );

  // Alice trying to activate profile WITHOUT redeeming code atomically must FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "ACTIVE",
      subscriptionPlan: "ANNUAL",
      activatedCode: codeId,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice trying to forge a higher plan (TENURE_PRO instead of ANNUAL) in batch must FAIL
  const badPlanBatch = aliceDb.batch();
  badPlanBatch.update(aliceDb.collection("activation_codes").doc(codeId), {
    redeemed: true,
    redeemedByUid: ALICE_UID,
    redeemedByName: "الأستاذ محمد أمين",
    redeemedByEmail: "alice@example.com",
    redeemedAt: new Date(Date.now() - 1500),
    updatedAt: new Date(Date.now() - 1500),
  });
  badPlanBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    subscriptionStatus: "ACTIVE",
    subscriptionPlan: "TENURE_PRO",
    activatedCode: codeId,
    activatedAt: new Date(Date.now() - 1500),
    expiresAt: new Date(Date.now() + 365 * 86400 * 1000),
    updatedAt: new Date(Date.now() - 1500),
  });
  await assertFails(badPlanBatch.commit());

  // Valid atomic batch redeeming code AND activating Alice's profile succeeds!
  const goodBatch = aliceDb.batch();
  goodBatch.update(aliceDb.collection("activation_codes").doc(codeId), {
    redeemed: true,
    redeemedByUid: ALICE_UID,
    redeemedByName: "الأستاذ محمد أمين",
    redeemedByEmail: "alice@example.com",
    redeemedAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  goodBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    subscriptionStatus: "ACTIVE",
    subscriptionPlan: "ANNUAL",
    activatedCode: codeId,
    activatedAt: new Date(Date.now() - 1000),
    expiresAt: new Date(Date.now() + 365 * 86400 * 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(goodBatch.commit());

  // Bob attempting to reuse the already-redeemed code MUST FAIL
  const reuseBatch = bobDb.batch();
  reuseBatch.update(bobDb.collection("activation_codes").doc(codeId), {
    redeemed: true,
    redeemedByUid: BOB_UID,
    redeemedByName: "بوب",
    redeemedByEmail: "bob@example.com",
    redeemedAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  });
  reuseBatch.update(bobDb.collection("users").doc(BOB_UID), {
    subscriptionStatus: "ACTIVE",
    subscriptionPlan: "ANNUAL",
    activatedCode: codeId,
    activatedAt: new Date(Date.now() - 500),
    expiresAt: new Date(Date.now() + 365 * 86400 * 1000),
    updatedAt: new Date(Date.now() - 500),
  });
  await assertFails(reuseBatch.commit());
});

test("Exclusive admin email & one-time 3-day trial upgrade on FREE accounts", async () => {
  const otherVerifiedUserDb = testEnv.authenticatedContext("other_teacher_99", {
    email: "teacher@example.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Even if another user tries admin operations, all admin collections deny them
  await assertFails(otherVerifiedUserDb.collection("subscription_requests").get());
  await assertFails(otherVerifiedUserDb.collection("activation_codes").get());
  await assertFails(
    otherVerifiedUserDb.collection("app_settings").doc("payment_config").set({
      accountHolder: "Other",
      ccpAccount: "123",
      baridiMobRip: "00799999000000000123",
      supportContact: "other@example.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Existing FREE profile can upgrade once to 3-day TRIAL with trialStartedAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "TRIAL",
      subscriptionPlan: "NONE",
      trialStartedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot reset or re-extend trialStartedAt a second time
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      trialStartedAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});



