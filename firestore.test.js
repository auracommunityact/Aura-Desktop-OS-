const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      planTier: "COMMUNITY",
      storageQuotaBytes: 1024,
      storageUsedBytes: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserProfile: owner create, partial update, cross-user denial, and privilege escalation denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Ubuntu",
      email: "alice@example.com",
      planTier: "COMMUNITY",
      storageQuotaBytes: 10737418240,
      storageUsedBytes: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice ACT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Plan tier escalation blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "ENTERPRISE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Pwned", updatedAt: new Date(Date.now() - 1000) }));
});

test("DesktopSettings: owner create, update, bounds check, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("desktop").set({
      userId: ALICE_UID,
      serverApiUrl: "https://desktop.auracommunityact.org",
      resolutionPreset: "FHD_1080P",
      fullscreenPreferred: true,
      touchpadSensitivity: 1.2,
      pointerSpeed: 1.0,
      keyboardLayout: "US_QWERTY",
      autoReconnect: true,
      themeMode: "OBSIDIAN_DARK",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("desktop").update({
      touchpadSensitivity: 1.8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Sensitivity out of bounds rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("desktop").update({
      touchpadSensitivity: 99.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("desktop").update({
      autoReconnect: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").get());
});

test("SessionRecord: owner create, update, terminal state locking, and list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_01").set({
      userId: ALICE_UID,
      remoteSessionId: "sess_01",
      serverNode: "ubuntu-node-01",
      desktopEnv: "XFCE4",
      resolution: "1920x1080",
      status: "RUNNING",
      lastLatencyMs: 24,
      startedAtEpochMs: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());

  // Stop session (terminal state)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_01").update({
      status: "STOPPED",
      endedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: cannot mutate STOPPED session
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_01").update({
      status: "RUNNING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("TransferRecord: owner create and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_1").set({
      userId: ALICE_UID,
      fileName: "report.pdf",
      direction: "UPLOAD",
      sizeBytes: 204800,
      mimeType: "application/pdf",
      status: "COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transfers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transfers").get());
});
