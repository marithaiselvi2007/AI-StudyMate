const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated user cannot read or write any user profile or subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@example.com",
      onboardingCompleted: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("documents").get());
});

test("Owner can create, read, and update their profile; cross-user access and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Student",
      email: "alice@example.com",
      studentCategory: "Undergraduate student",
      preferredLanguage: "English",
      subjects: ["Physics", "Calculus"],
      preferredStudyDurationMin: 45,
      dailyStudyTargetMin: 90,
      preferredDifficulty: "Medium",
      onboardingCompleted: true,
      totalStudyMinutes: 0,
      currentStreakDays: 0,
      lastStudyEpochDay: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Valid partial profile update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage study documents, quiz attempts, study tasks, and achievements", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Documents
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Thermodynamics Notes.pdf",
      subject: "Physics",
      fileSizeBytes: 124500,
      pageCount: 12,
      chunkCount: 28,
      status: "READY",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("documents").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("documents").get());

  // Reject @DocumentId "id" key in write payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_2").set({
      id: "doc_2",
      userId: ALICE_UID,
      title: "Bad.pdf",
      subject: "Math",
      fileSizeBytes: 100,
      pageCount: 1,
      chunkCount: 1,
      status: "READY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Quiz attempts (create + list succeeds, update fails)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quiz_attempts").doc("quiz_1").set({
      userId: ALICE_UID,
      documentId: "doc_1",
      documentTitle: "Thermodynamics Notes.pdf",
      topic: "Entropy",
      difficulty: "Medium",
      totalQuestions: 5,
      correctCount: 4,
      scorePercent: 80,
      weakTopics: ["Carnot Cycle"],
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quiz_attempts").doc("quiz_1").update({
      scorePercent: 100,
    })
  );

  // Study tasks
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Review Chapter 3",
      subject: "Physics",
      topic: "Entropy",
      targetDateEpochDay: 20440,
      durationMinutes: 45,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_tasks").doc("task_1").update({
      completed: true,
      completedAtEpochMs: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Achievements
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("first_pdf").set({
      userId: ALICE_UID,
      badgeKey: "first_pdf",
      title: "First PDF Uploaded",
      unlockedAtEpochMs: Date.now(),
      createdAt: now,
    })
  );
});
