const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-ivritmas-04a2aeb2-90fe-43c0-963a-b575f061819c";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function getNamedDb(context) {
  return context.firestore({ databaseId: DATABASE_ID });
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = getNamedDb(testEnv.unauthenticatedContext());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("wordProgress").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      xpTotal: 0,
      currentStreak: 0,
      longestStreak: 0,
      dailyGoalXp: 50,
      todayXp: 0,
      lastStudyDayKey: "2026-11-17",
      wordsMasteredCount: 0,
      totalReviewsCount: 0,
      themePreference: "SYSTEM",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserStudyProfile: owner create, partial update, cross-user & ghost-field rejection", async () => {
  const aliceDb = getNamedDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getNamedDb(testEnv.authenticatedContext(BOB_UID));
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      xpTotal: 25,
      currentStreak: 1,
      longestStreak: 1,
      dailyGoalXp: 50,
      todayXp: 25,
      lastStudyDayKey: "2026-11-17",
      wordsMasteredCount: 2,
      totalReviewsCount: 5,
      themePreference: "DARK",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update on mutable fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xpTotal: 60,
      todayXp: 60,
      themePreference: "LIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      xpTotal: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("WordProgressDoc, LessonProgressDoc, StudyActivityDoc: owner CRUD and cross-user denial", async () => {
  const aliceDb = getNamedDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getNamedDb(testEnv.authenticatedContext(BOB_UID));
  const ts = new Date(Date.now() - 5000);

  // Empty subcollection list succeeds for owner, fails for other user
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("wordProgress").get()
  );

  // Create word progress (no @DocumentId `id` field in payload)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w_shalom").set({
      userId: ALICE_UID,
      wordId: "w_shalom",
      hebrewText: "שלום",
      masteryLevel: 3,
      mastered: false,
      reviewCount: 4,
      correctCount: 3,
      pronunciationBestScore: 88,
      lastReviewedDayKey: "2026-11-17",
      nextReviewEpochMs: Date.now() + 86400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w_shalom").update({
      masteryLevel: 4,
      mastered: true,
      reviewCount: 5,
      correctCount: 4,
      pronunciationBestScore: 94,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w_toda").set({
      id: "w_toda",
      userId: ALICE_UID,
      wordId: "w_toda",
      hebrewText: "תודה",
      masteryLevel: 1,
      mastered: false,
      reviewCount: 1,
      correctCount: 1,
      pronunciationBestScore: 80,
      lastReviewedDayKey: "2026-11-17",
      nextReviewEpochMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Lesson progress create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("u1_l1").set({
      userId: ALICE_UID,
      lessonId: "u1_l1",
      completed: true,
      bestScorePercent: 95,
      xpEarned: 35,
      completionsCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Study activity create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyActivity").doc("2026-11-17").set({
      userId: ALICE_UID,
      dayKey: "2026-11-17",
      xpEarned: 35,
      reviewsCompleted: 6,
      lessonsCompleted: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user reads/writes rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("u1_l1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("studyActivity").doc("2026-11-17").get()
  );
});
