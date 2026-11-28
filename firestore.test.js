const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_owner_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function buildValidSettings(uid, now) {
  return {
    userId: uid,
    pgName: "Shri Ganesh Boys PG",
    ownerEmails: "owner@pg.com",
    dailySummaryTime: "21:00",
    timeZone: "Asia/Kolkata",
    dailyEmailEnabled: true,
    sendSummaryWhenNoVisitors: true,
    webAppUrl: "https://script.google.com/macros/s/example/exec",
    createdAt: now,
    updatedAt: now,
  };
}

function buildValidVisitor(uid, requestId, now) {
  return {
    userId: uid,
    entryId: "PGV-A1B2C3D4",
    visitorName: "Rahul Sharma",
    purpose: "Visiting a resident",
    residentRoom: "Arjun / B-204",
    mobileNumber: "+919876543210",
    visitorCount: 2,
    vehicleNumber: "MH12AB1234",
    remarks: "Bringing luggage",
    submissionChannel: "KIOSK",
    privacyAcknowledged: true,
    visitStatus: "CHECKED_IN",
    requestId: requestId,
    submittedAt: now,
  };
}

test("Unauthenticated user: cannot read or write settings or visitors", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("config").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("visitors").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("config")
      .set(buildValidSettings(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("visitors").doc("req-12345678")
      .set(buildValidVisitor(ALICE_UID, "req-12345678", now))
  );
});

test("Settings: owner can create and update config; rejects ghost fields, invalid pgName, or immutable tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const configRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("config");

  await assertSucceeds(configRef.set(buildValidSettings(ALICE_UID, created)));
  await assertSucceeds(configRef.get());

  await assertSucceeds(
    configRef.update({
      pgName: "Sunrise Residency PG",
      dailyEmailEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("settings").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other")
      .set(buildValidSettings(ALICE_UID, created))
  );
  await assertFails(
    configRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    configRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    configRef.update({
      pgName: "A",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Visitors: owner can create check-in, transition to CHECKED_OUT once, and query list; rejects tampering or double checkout", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const visitorsCol = aliceDb.collection("users").doc(ALICE_UID).collection("visitors");

  // Empty subcollection list must succeed
  await assertSucceeds(visitorsCol.get());

  // Full check-in create succeeds
  const req1 = "req-11112222";
  await assertSucceeds(visitorsCol.doc(req1).set(buildValidVisitor(ALICE_UID, req1, now)));

  // Minimal payload omitting optional mobileNumber, vehicleNumber, remarks succeeds
  const req2 = "req-33334444";
  await assertSucceeds(
    visitorsCol.doc(req2).set({
      userId: ALICE_UID,
      entryId: "PGV-33334444",
      visitorName: "Amit Patel",
      purpose: "Food delivery",
      residentRoom: "Room 101",
      visitorCount: 1,
      submissionChannel: "QR",
      privacyAcknowledged: true,
      visitStatus: "CHECKED_IN",
      requestId: req2,
      submittedAt: now,
    })
  );

  // Tampering with visitorName on update is forbidden
  await assertFails(visitorsCol.doc(req1).update({ visitorName: "Tampered Name" }));

  // Valid CHECKED_IN -> CHECKED_OUT transition succeeds
  await assertSucceeds(
    visitorsCol.doc(req1).update({
      visitStatus: "CHECKED_OUT",
      checkedOutAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: subsequent update or reverting back to CHECKED_IN fails
  await assertFails(
    visitorsCol.doc(req1).update({
      visitStatus: "CHECKED_IN",
      checkedOutAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    visitorsCol.doc(req1).update({
      visitStatus: "CHECKED_OUT",
      checkedOutAt: new Date(Date.now() - 500),
    })
  );

  // Populated list query succeeds
  await assertSucceeds(visitorsCol.get());

  // Delete by owner succeeds
  await assertSucceeds(visitorsCol.doc(req2).delete());
});

test("Visitors: rejects invalid fields, @DocumentId id key, bad mobile, bad count, future timestamp, and missing consent", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const visitorsCol = aliceDb.collection("users").doc(ALICE_UID).collection("visitors");

  await assertFails(
    visitorsCol.doc("req-bad-id-01").set({
      id: "req-bad-id-01",
      ...buildValidVisitor(ALICE_UID, "req-bad-id-01", now),
    })
  );
  await assertFails(
    visitorsCol.doc("req-bad-mob1").set({
      ...buildValidVisitor(ALICE_UID, "req-bad-mob1", now),
      mobileNumber: "12345",
    })
  );
  await assertFails(
    visitorsCol.doc("req-bad-purp").set({
      ...buildValidVisitor(ALICE_UID, "req-bad-purp", now),
      purpose: "Random Unknown Purpose",
    })
  );
  await assertFails(
    visitorsCol.doc("req-bad-cnt1").set({
      ...buildValidVisitor(ALICE_UID, "req-bad-cnt1", now),
      visitorCount: 25,
    })
  );
  await assertFails(
    visitorsCol.doc("req-bad-priv").set({
      ...buildValidVisitor(ALICE_UID, "req-bad-priv", now),
      privacyAcknowledged: false,
    })
  );
  await assertFails(
    visitorsCol.doc("req-bad-time").set({
      ...buildValidVisitor(ALICE_UID, "req-bad-time", new Date(Date.now() + 60000)),
    })
  );
  await assertFails(
    visitorsCol.doc("req-bad-status").set({
      ...buildValidVisitor(ALICE_UID, "req-bad-status", now),
      visitStatus: "CHECKED_OUT",
    })
  );
  await assertFails(
    visitorsCol.doc("req-ghost-01").set({
      ...buildValidVisitor(ALICE_UID, "req-ghost-01", now),
      isVerified: true,
    })
  );
});

test("Cross-user isolation: Bob cannot read, create, checkout, or delete Alice's settings or visitors", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).collection("settings").doc("config")
      .set(buildValidSettings(ALICE_UID, now));
    await db.collection("users").doc(ALICE_UID).collection("visitors").doc("req-alice-01")
      .set(buildValidVisitor(ALICE_UID, "req-alice-01", now));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("config").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("visitors").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("visitors").doc("req-alice-01").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("visitors").doc("req-alice-01")
      .update({ visitStatus: "CHECKED_OUT", checkedOutAt: now })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("visitors").doc("req-alice-01").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("visitors").doc("req-bob-hijack")
      .set(buildValidVisitor(ALICE_UID, "req-bob-hijack", now))
  );
});

function buildValidResidentMovement(uid, requestId, now) {
  return {
    userId: uid,
    entryId: "PGR-A1B2C3D4",
    studentName: "Rohan Deshmukh",
    roomNumber: "B-204",
    mobileNumber: "+919876543210",
    residentId: "STU-2026-104",
    purpose: "College / Class",
    timeOutIst: "27-Nov-2026, 09:55 PM",
    timeInIst: "27-Nov-2026, 09:55 PM",
    expectedReturnTime: "10:30 PM Today",
    submissionChannel: "QR",
    privacyAcknowledged: true,
    movementStatus: "OUT",
    requestId: requestId,
    submittedAt: now,
  };
}

test("ResidentMovements: owner can create mandatory log, mark RETURNED once, and query list; rejects missing mandatory fields or cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 3000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("resident_movements");

  await assertSucceeds(col.get());
  const req1 = "res-11112222";
  await assertSucceeds(col.doc(req1).set(buildValidResidentMovement(ALICE_UID, req1, now)));

  // Reject missing mandatory field (e.g. expectedReturnTime)
  const bad = buildValidResidentMovement(ALICE_UID, "res-bad-missing", now);
  delete bad.expectedReturnTime;
  await assertFails(col.doc("res-bad-missing").set(bad));

  // Reject unauthenticated and cross-user reads/writes
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("resident_movements").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("resident_movements").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("resident_movements").doc(req1)
      .update({ movementStatus: "RETURNED", timeInIst: "27-Nov-2026, 10:20 PM", returnedAt: now })
  );

  // Valid OUT -> RETURNED transition succeeds
  await assertSucceeds(
    col.doc(req1).update({
      movementStatus: "RETURNED",
      timeInIst: "27-Nov-2026, 10:20 PM",
      returnedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal-state lock: second update fails
  await assertFails(
    col.doc(req1).update({
      movementStatus: "OUT",
      timeInIst: "27-Nov-2026, 10:25 PM",
      returnedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(col.doc(req1).delete());
});

