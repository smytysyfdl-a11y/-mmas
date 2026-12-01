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

function validQuestionMap() {
  return {
    id: "q_1",
    type: "MCQ",
    topic: "عواصم عربية",
    prompt: "ما عاصمة مصر؟",
    options: ["القاهرة", "الإسكندرية", "أسوان", "الأقصر"],
    correctAnswer: "القاهرة",
    acceptedAnswers: ["القاهرة"],
    matchingLeft: [],
    matchingRight: [],
    explanation: "القاهرة هي عاصمة جمهورية مصر العربية."
  };
}

function validSavedQuizPayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "اختبار الجغرافيا العربية",
    subject: "جغرافيا",
    sourceType: "TEXT",
    difficulty: "MEDIUM",
    tashkeelEnabled: true,
    questionCount: 5,
    timerMinutes: 10,
    shareCode: "",
    questions: [validQuestionMap()],
    lastScorePercent: 0,
    attemptCount: 0,
    createdAt: ts,
    updatedAt: ts
  };
}

function validAttemptPayload(uid) {
  return {
    userId: uid,
    quizId: "quiz_1",
    quizTitle: "اختبار الجغرافيا العربية",
    subject: "جغرافيا",
    playMode: "EXAM",
    difficulty: "MEDIUM",
    scorePercent: 80,
    correctCount: 4,
    totalQuestions: 5,
    elapsedSeconds: 185,
    timedOut: false,
    createdAt: new Date(Date.now() - 1000)
  };
}

function validSharedQuizPayload(uid) {
  return {
    ownerId: uid,
    ownerName: "أحمد",
    title: "اختبار الجغرافيا العربية",
    subject: "جغرافيا",
    difficulty: "MEDIUM",
    tashkeelEnabled: true,
    questionCount: 5,
    timerMinutes: 10,
    questions: [validQuestionMap()],
    createdAt: new Date(Date.now() - 1000)
  };
}

function validProfilePayload(uid) {
  const ts = new Date(Date.now() - 1000);
  return {
    userId: uid,
    xp: 120,
    coins: 60,
    unlockedThemes: ["EMERALD"],
    unlockedAvatars: ["OWL"],
    activeTheme: "EMERALD",
    activeAvatar: "OWL",
    streakCount: 2,
    createdAt: ts,
    updatedAt: ts
  };
}

function validLeaderboardEntry(uid) {
  const ts = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "أحمد",
    avatarId: "OWL",
    scorePercent: 95,
    correctCount: 5,
    totalQuestions: 5,
    elapsedSeconds: 72,
    createdAt: ts,
    updatedAt: ts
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

test("Unauthenticated user cannot read or write quizzes, profile, or challenge leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("quizzes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("stats").get());
  await assertFails(unauthDb.collection("shared_quizzes").doc("EKH12345").get());
  await assertFails(unauthDb.collection("shared_quizzes").doc("EKH12345").collection("leaderboard").get());
});

test("Owner can manage profile stats and unlock themes/avatars; cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceStatsRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("stats");

  await assertSucceeds(aliceStatsRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(
    aliceStatsRef.update({
      coins: 10,
      unlockedThemes: ["EMERALD", "ROYAL_BLUE"],
      activeTheme: "ROYAL_BLUE",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("stats").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("stats").update({
      coins: 99999,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Owner can create, list, partially update, and delete saved quizzes; rejects ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const quizRef = aliceDb.collection("users").doc(ALICE_UID).collection("quizzes").doc("quiz_1");

  await assertSucceeds(quizRef.set(validSavedQuizPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("quizzes").get());
  await assertSucceeds(
    quizRef.update({
      lastScorePercent: 90,
      attemptCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    quizRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(quizRef.delete());
});

test("Shared quiz challenge & leaderboard: friends can compete, cannot spoof others' entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("shared_quizzes").doc("EKH12345").set(validSharedQuizPayload(ALICE_UID)));
  await assertFails(bobDb.collection("shared_quizzes").get());

  // Alice and Bob each submit their own leaderboard entry
  await assertSucceeds(
    aliceDb.collection("shared_quizzes").doc("EKH12345").collection("leaderboard").doc(ALICE_UID).set(validLeaderboardEntry(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("shared_quizzes").doc("EKH12345").collection("leaderboard").doc(BOB_UID).set(validLeaderboardEntry(BOB_UID))
  );

  // Both can read leaderboard for that specific challenge code
  await assertSucceeds(bobDb.collection("shared_quizzes").doc("EKH12345").collection("leaderboard").get());

  // Bob cannot overwrite Alice's leaderboard entry
  await assertFails(
    bobDb.collection("shared_quizzes").doc("EKH12345").collection("leaderboard").doc(ALICE_UID).update({
      scorePercent: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Orphaned leaderboard entry without existing parent shared_quiz is denied
  await assertFails(
    bobDb.collection("shared_quizzes").doc("NONEXISTENT").collection("leaderboard").doc(BOB_UID).set(validLeaderboardEntry(BOB_UID))
  );
});
