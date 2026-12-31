const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "ranaadeelhub@gmail.com";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("attacker_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function aliceContext() {
  return testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  });
}

function bobContext() {
  return testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  });
}

function baseUserDoc(uid, batvioUserId, email, displayName) {
  const now = pastDate(5000);
  return {
    uid,
    batvioUserId,
    email,
    displayName,
    membershipStatus: "FREE",
    planId: "",
    planName: "",
    lifetime: false,
    suspended: false,
    latestRequestId: "",
    latestRequestStatus: "",
    registrationDate: now,
    lastActiveAt: now,
    updatedAt: now,
  };
}

async function seedPlan(planId = "monthly") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("membershipPlans").doc(planId).set({
      planId,
      name: "Monthly Premium",
      description: "Full monthly access",
      pricePkr: 500,
      durationDays: 30,
      lifetime: false,
      features: ["Unlimited Business profiles", "Advanced PDF exports"],
      active: true,
      sortOrder: 1,
      updatedBy: ADMIN_EMAIL,
      updatedAt: pastDate(10000),
    });
  });
}

async function seedAdminRole(uid = ADMIN_UID, role = "OWNER") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admin_roles").doc(uid).set({
      uid,
      role,
      active: true,
      grantedBy: "bootstrap",
      grantedAt: pastDate(10000),
    });
  });
}

async function seedAliceRegistered() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("counters").doc("users").set({
      nextSeq: 100002,
      updatedAt: pastDate(10000),
    });
    await db.collection("userIdIndex").doc("BAT-100001").set({
      uid: ALICE_UID,
      createdAt: pastDate(10000),
    });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .set(baseUserDoc(ALICE_UID, "BAT-100001", "alice@example.com", "Alice"));
  });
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

test("Unauthenticated user cannot read or write any membership collection", async () => {
  await seedAliceRegistered();
  await seedPlan("monthly");
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("membershipPlans").get());
  await assertFails(unauthDb.collection("appConfig").doc("paymentSettings").get());
  await assertFails(unauthDb.collection("paymentRequests").get());
  await assertFails(unauthDb.collection("adminLogs").get());
});

test("First user atomic registration creates counter, userIdIndex, and FREE profile", async () => {
  const aliceDb = aliceContext().firestore();
  const batch = aliceDb.batch();
  const now = pastDate(3000);

  batch.set(aliceDb.collection("counters").doc("users"), {
    nextSeq: 100002,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("userIdIndex").doc("BAT-100001"), {
    uid: ALICE_UID,
    createdAt: now,
  });
  batch.set(
    aliceDb.collection("users").doc(ALICE_UID),
    baseUserDoc(ALICE_UID, "BAT-100001", "alice@example.com", "Alice")
  );

  await assertSucceeds(batch.commit());
});

test("Normal user cannot self-register as PREMIUM or skip User ID counter", async () => {
  const aliceDb = aliceContext().firestore();
  const now = pastDate(3000);

  const badBatch = aliceDb.batch();
  badBatch.set(aliceDb.collection("counters").doc("users"), {
    nextSeq: 100002,
    updatedAt: now,
  });
  badBatch.set(aliceDb.collection("userIdIndex").doc("BAT-100001"), {
    uid: ALICE_UID,
    createdAt: now,
  });
  badBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
    ...baseUserDoc(ALICE_UID, "BAT-100001", "alice@example.com", "Alice"),
    membershipStatus: "PREMIUM",
    lifetime: true,
  });

  await assertFails(badBatch.commit());

  await assertFails(
    aliceDb.collection("counters").doc("users").set({
      nextSeq: 100050,
      updatedAt: now,
    })
  );
});

test("Cross-user isolation: Bob cannot read or edit Alice profile or list all users", async () => {
  await seedAliceRegistered();
  const bobDb = bobContext().firestore();

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("userIdIndex").doc("BAT-100001").get());
});

test("Self-upgrade blocked: Alice cannot change membershipStatus to PREMIUM or add ghost fields", async () => {
  await seedAliceRegistered();
  const aliceDb = aliceContext().firestore();

  // Normal heartbeat/displayName update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Khan",
      lastActiveAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Direct upgrade to PREMIUM rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipStatus: "PREMIUM",
      updatedAt: pastDate(500),
    })
  );

  // Changing batvioUserId rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      batvioUserId: "BAT-999999",
      updatedAt: pastDate(500),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice",
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Email spoofing attack fails when email_verified is false", async () => {
  await seedAliceRegistered();
  const spoofDb = spoofedAdminContext().firestore();

  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("users").doc(ALICE_UID).update({
      membershipStatus: "PREMIUM",
      lifetime: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(spoofDb.collection("adminLogs").get());
});

test("Atomic payment submission with txRef lock & proof succeeds; duplicate txRef fails", async () => {
  await seedAliceRegistered();
  await seedPlan("monthly");
  const aliceDb = aliceContext().firestore();
  const now = pastDate(2000);
  const reqId = "req_001";
  const normRef = "jc987654321";

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("paymentRequests").doc(reqId), {
    uid: ALICE_UID,
    batvioUserId: "BAT-100001",
    userEmail: "alice@example.com",
    userName: "Alice",
    planId: "monthly",
    planName: "Monthly Premium",
    amountPkr: 500,
    method: "JAZZCASH",
    transactionRef: "JC-987654321",
    normalizedRef: normRef,
    hasScreenshot: true,
    status: "PENDING",
    reviewedBy: "",
    rejectReason: "",
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("txRefs").doc(normRef), {
    uid: ALICE_UID,
    requestId: reqId,
    createdAt: now,
  });
  batch.set(aliceDb.collection("paymentProofs").doc(reqId), {
    uid: ALICE_UID,
    contentType: "image/jpeg",
    base64Data: "A".repeat(200),
    createdAt: now,
  });
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    membershipStatus: "PENDING",
    latestRequestId: reqId,
    latestRequestStatus: "PENDING",
    lastActiveAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Query own paymentRequests succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("paymentRequests").where("uid", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("paymentRequests").get());

  // Uploading proof NEVER auto-activates; Alice cannot approve own request
  await assertFails(
    aliceDb.collection("paymentRequests").doc(reqId).update({
      status: "APPROVED",
      reviewedBy: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Duplicate transaction reference blocked!
  const dupBatch = aliceDb.batch();
  dupBatch.set(aliceDb.collection("paymentRequests").doc("req_002"), {
    uid: ALICE_UID,
    batvioUserId: "BAT-100001",
    userEmail: "alice@example.com",
    userName: "Alice",
    planId: "monthly",
    planName: "Monthly Premium",
    amountPkr: 500,
    method: "JAZZCASH",
    transactionRef: "JC-987654321",
    normalizedRef: normRef,
    hasScreenshot: false,
    status: "PENDING",
    reviewedBy: "",
    rejectReason: "",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  dupBatch.set(aliceDb.collection("txRefs").doc(normRef), {
    uid: ALICE_UID,
    requestId: "req_002",
    createdAt: pastDate(1000),
  });
  await assertFails(dupBatch.commit());
});

test("Verified Admin can approve pending request once, update user, log action; duplicate approval blocked", async () => {
  await seedAdminRole(ADMIN_UID);
  await seedAliceRegistered();
  await seedPlan("monthly");

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(8000);
    await db.collection("paymentRequests").doc("req_100").set({
      uid: ALICE_UID,
      batvioUserId: "BAT-100001",
      userEmail: "alice@example.com",
      userName: "Alice",
      planId: "monthly",
      planName: "Monthly Premium",
      amountPkr: 500,
      method: "EASYPAISA",
      transactionRef: "EP-112233",
      normalizedRef: "ep112233",
      hasScreenshot: false,
      status: "PENDING",
      reviewedBy: "",
      rejectReason: "",
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = adminContext().firestore();
  const now = pastDate(1000);
  const expiry = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);

  const approveBatch = adminDb.batch();
  approveBatch.update(adminDb.collection("paymentRequests").doc("req_100"), {
    status: "APPROVED",
    reviewedBy: ADMIN_EMAIL,
    rejectReason: "",
    reviewedAt: now,
    updatedAt: now,
  });
  approveBatch.update(adminDb.collection("users").doc(ALICE_UID), {
    membershipStatus: "PREMIUM",
    planId: "monthly",
    planName: "Monthly Premium",
    lifetime: false,
    suspended: false,
    activatedAt: now,
    expiryAt: expiry,
    latestRequestId: "req_100",
    latestRequestStatus: "APPROVED",
    updatedAt: now,
  });
  approveBatch.set(adminDb.collection("membershipHistory").doc("hist_1"), {
    uid: ALICE_UID,
    batvioUserId: "BAT-100001",
    action: "APPROVED",
    previousStatus: "FREE",
    newStatus: "PREMIUM",
    planName: "Monthly Premium",
    note: "Payment verified",
    actorEmail: ADMIN_EMAIL,
    createdAt: now,
  });
  approveBatch.set(adminDb.collection("adminLogs").doc("log_1"), {
    adminUid: ADMIN_UID,
    adminEmail: ADMIN_EMAIL,
    action: "APPROVE_PAYMENT",
    targetUid: ALICE_UID,
    targetBatvioId: "BAT-100001",
    details: "Approved req_100 for Monthly Premium (PKR 500)",
    createdAt: now,
  });
  await assertSucceeds(approveBatch.commit());

  // Duplicate approval blocked by terminal-state lock!
  await assertFails(
    adminDb.collection("paymentRequests").doc("req_100").update({
      status: "APPROVED",
      reviewedBy: ADMIN_EMAIL,
      rejectReason: "",
      reviewedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Admin logs are append-only (cannot be altered or deleted)
  await assertFails(
    adminDb.collection("adminLogs").doc("log_1").delete()
  );
});

test("Only Admin can configure plans and Pakistani payment settings; users can read them", async () => {
  await seedAdminRole(ADMIN_UID);
  const adminDb = adminContext().firestore();
  const aliceDb = aliceContext().firestore();
  const now = pastDate(1000);

  await assertFails(
    aliceDb.collection("membershipPlans").doc("monthly").set({
      planId: "monthly",
      name: "Free Hack",
      description: "Free",
      pricePkr: 0,
      durationDays: 9999,
      lifetime: true,
      features: [],
      active: true,
      sortOrder: 1,
      updatedBy: "alice@example.com",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("membershipPlans").doc("monthly").set({
      planId: "monthly",
      name: "Monthly Premium",
      description: "30-day access",
      pricePkr: 500,
      durationDays: 30,
      lifetime: false,
      features: ["Priority support", "Extended Business profiles"],
      active: true,
      sortOrder: 1,
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("appConfig").doc("paymentSettings").set({
      bankName: "",
      accountTitle: "",
      accountNumberIban: "",
      jazzCashNumber: "",
      easypaisaNumber: "",
      instructions: "Configure your payment details here.",
      contactPhone: "",
      contactEmail: ADMIN_EMAIL,
      contactNote: "Message Admin with your BATVIO User ID.",
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("membershipPlans").get());
  await assertSucceeds(
    aliceDb.collection("appConfig").doc("paymentSettings").get()
  );
  await assertFails(
    aliceDb.collection("appConfig").doc("paymentSettings").update({
      jazzCashNumber: "03000000000",
      updatedAt: now,
    })
  );
});

test("14-day TRIAL registration succeeds with serverTimestamp; forged 30-day trial fails; trial reset blocked", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  const bobDb = bobContext().firestore();
  const now = new Date();
  const fourteenDays = new Date(now.getTime() + 14 * 24 * 60 * 60 * 1000);
  const thirtyDays = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000);

  // Forged 30-day trial MUST fail
  const forgedBatch = bobDb.batch();
  forgedBatch.set(bobDb.collection("counters").doc("users"), {
    nextSeq: 100002,
    updatedAt: serverTimestamp(),
  });
  forgedBatch.set(bobDb.collection("userIdIndex").doc("BAT-100001"), {
    uid: BOB_UID,
    createdAt: serverTimestamp(),
  });
  forgedBatch.set(bobDb.collection("users").doc(BOB_UID), {
    uid: BOB_UID,
    batvioUserId: "BAT-100001",
    email: "bob@example.com",
    displayName: "Bob",
    photoUrl: "https://example.com/bob.png",
    membershipStatus: "TRIAL",
    planId: "",
    planName: "14-Day Free Trial",
    lifetime: false,
    suspended: false,
    trialUsed: true,
    trialStartAt: serverTimestamp(),
    trialExpiryAt: thirtyDays,
    latestRequestId: "",
    latestRequestStatus: "",
    registrationDate: serverTimestamp(),
    lastActiveAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertFails(forgedBatch.commit());

  // Legitimate 14-day trial MUST succeed
  const okBatch = bobDb.batch();
  okBatch.set(bobDb.collection("counters").doc("users"), {
    nextSeq: 100002,
    updatedAt: serverTimestamp(),
  });
  okBatch.set(bobDb.collection("userIdIndex").doc("BAT-100001"), {
    uid: BOB_UID,
    createdAt: serverTimestamp(),
  });
  okBatch.set(bobDb.collection("users").doc(BOB_UID), {
    uid: BOB_UID,
    batvioUserId: "BAT-100001",
    email: "bob@example.com",
    displayName: "Bob",
    photoUrl: "https://example.com/bob.png",
    membershipStatus: "TRIAL",
    planId: "",
    planName: "14-Day Free Trial",
    lifetime: false,
    suspended: false,
    trialUsed: true,
    trialStartAt: serverTimestamp(),
    trialExpiryAt: fourteenDays,
    latestRequestId: "",
    latestRequestStatus: "",
    registrationDate: serverTimestamp(),
    lastActiveAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(okBatch.commit());

  // Normal profile update including photoUrl MUST succeed
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      displayName: "Bob Updated",
      photoUrl: "https://example.com/bob2.png",
      lastActiveAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Resetting trialExpiryAt or trialUsed MUST fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      trialExpiryAt: thirtyDays,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      trialUsed: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Seed an expired trial and verify Action 3 transition to EXPIRED succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).update({
      trialExpiryAt: pastDate(60_000),
    });
  });
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      membershipStatus: "EXPIRED",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Email alone NEVER grants admin access without /admin_roles/{uid}", async () => {
  await seedAliceRegistered();
  // Even with verified admin email, missing /admin_roles doc denies admin reads/writes
  const emailOnlyDb = testEnv.authenticatedContext("email_only_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(emailOnlyDb.collection("users").get());
  await assertFails(emailOnlyDb.collection("admin_audit_logs").get());
  await assertFails(
    emailOnlyDb.collection("admin_roles").doc("email_only_uid").set({
      uid: "email_only_uid",
      role: "OWNER",
      active: true,
    })
  );
});

test("Privacy-safe usage_events, notifications read-only update, and immutable admin_audit_logs", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  await seedAdminRole(ADMIN_UID);
  await seedAliceRegistered();
  const aliceDb = aliceContext().firestore();
  const adminDb = adminContext().firestore();

  // Valid privacy-safe usage event succeeds; invalid eventType fails
  await assertSucceeds(
    aliceDb.collection("usage_events").doc("evt_1").set({
      uid: ALICE_UID,
      eventType: "FINANCE_ENTRY",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("usage_events").doc("evt_bad").set({
      uid: ALICE_UID,
      eventType: "FINANCE_ENTRY",
      amount: 5000,
      createdAt: serverTimestamp(),
    })
  );

  // Notification read flag update allowed; title mutation denied
  await aliceDb.collection("notifications").doc("n1").set({
    uid: ALICE_UID,
    dedupeKey: "trial_3d_1",
    type: "TRIAL_ENDING_3D",
    title: "Trial Ending in 3 Days",
    body: "Upgrade anytime",
    read: false,
    createdAt: serverTimestamp(),
  });
  await assertSucceeds(aliceDb.collection("notifications").doc("n1").update({ read: true }));
  await assertFails(aliceDb.collection("notifications").doc("n1").update({ title: "Spoofed" }));

  // Admin audit logs append-only
  await assertSucceeds(
    adminDb.collection("admin_audit_logs").doc("alog_1").set({
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      targetUid: ALICE_UID,
      targetBatvioId: "BAT-100001",
      action: "MANUAL_ACTIVATE",
      previousStatus: "FREE",
      newStatus: "PREMIUM",
      reason: "Verified payment",
      details: "Activated monthly",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(adminDb.collection("admin_audit_logs").doc("alog_1").delete());
});

test("Admin controls app_settings trial/paid plan days and coming-soon banner", async () => {
  const { serverTimestamp } = require("firebase/firestore");
  await seedAdminRole(ADMIN_UID);
  const adminDb = adminContext().firestore();
  const aliceDb = aliceContext().firestore();

  // Admin can save valid app_settings including paidPlanDurationDays and paidPlansComingSoon
  await assertSucceeds(
    adminDb.collection("app_settings").doc("global").set({
      paymentProvider: "MANUAL_VERIFICATION",
      trialDurationDays: 7,
      paidPlanDurationDays: 90,
      paidPlansComingSoon: true,
      manualVerificationEnabled: true,
      updatedBy: ADMIN_EMAIL,
      updatedAt: serverTimestamp(),
    })
  );

  // Regular user can read app_settings but CANNOT write it
  await assertSucceeds(aliceDb.collection("app_settings").doc("global").get());
  await assertFails(
    aliceDb.collection("app_settings").doc("global").update({
      paidPlanDurationDays: 3650,
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid paidPlanDurationDays rejected
  await assertFails(
    adminDb.collection("app_settings").doc("global").update({
      paidPlanDurationDays: 0,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    adminDb.collection("app_settings").doc("global").update({
      paidPlanDurationDays: 5000,
      updatedAt: serverTimestamp(),
    })
  );
});
