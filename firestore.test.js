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

test("Unauthenticated user: cannot read or write any PulseFit collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("weightLogs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w1").set({
      userId: ALICE_UID,
      title: "Morning Run",
      category: "RUNNING",
      intensity: "MODERATE",
      durationMinutes: 30,
      caloriesBurned: 320,
      dateKey: "2026-12-14",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserProfile: owner create, partial update, and rejection of shadow/immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Alice Runner",
      email: "alice@example.com",
      dailyStepGoal: 10000,
      dailyCalorieGoal: 600,
      dailyActiveMinutesGoal: 45,
      dailyWaterGoalMl: 2500,
      weeklyWorkoutGoal: 4,
      targetWeightKg: 64.5,
      useMetric: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial goal update
  await assertSucceeds(
    profileRef.update({
      dailyStepGoal: 12000,
      useMetric: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / role injection
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Workouts: owner CRUD, Kotlin-mirrored payload, query list, and negative bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const workoutsCol = aliceDb.collection("users").doc(ALICE_UID).collection("workouts");

  // Valid create without @DocumentId "id" key and omitting null optional keys
  await assertSucceeds(
    workoutsCol.doc("w_1").set({
      userId: ALICE_UID,
      title: "Tempo Run",
      category: "RUNNING",
      intensity: "VIGOROUS",
      durationMinutes: 42,
      caloriesBurned: 480,
      distanceKm: 7.5,
      notes: "Felt strong on final km",
      dateKey: "2026-12-14",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update
  await assertSucceeds(
    workoutsCol.doc("w_1").update({
      durationMinutes: 45,
      caloriesBurned: 510,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query matching Kotlin observeWorkouts
  await assertSucceeds(workoutsCol.orderBy("createdAt", "desc").get());

  // Reject @DocumentId "id" key in payload
  await assertFails(
    workoutsCol.doc("w_bad_id").set({
      id: "w_bad_id",
      userId: ALICE_UID,
      title: "Bad ID Field",
      category: "STRENGTH",
      intensity: "MODERATE",
      durationMinutes: 30,
      caloriesBurned: 200,
      dateKey: "2026-12-14",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    workoutsCol.doc("w_future").set({
      userId: ALICE_UID,
      title: "Future Run",
      category: "RUNNING",
      intensity: "LIGHT",
      durationMinutes: 20,
      caloriesBurned: 150,
      dateKey: "2026-12-14",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid category enum
  await assertFails(
    workoutsCol.doc("w_bad_cat").set({
      userId: ALICE_UID,
      title: "Unknown",
      category: "flying",
      intensity: "LIGHT",
      durationMinutes: 20,
      caloriesBurned: 150,
      dateKey: "2026-12-14",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation: Bob cannot read, update, or delete Alice's workout
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").delete());

  // Owner delete succeeds
  await assertSucceeds(workoutsCol.doc("w_1").delete());
});

test("DailyLogs & WeightLogs: owner CRUD and path/dateKey integrity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const dailyRef = aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-14");
  await assertSucceeds(
    dailyRef.set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      steps: 6420,
      waterMl: 1250,
      manualActiveMinutes: 15,
      manualCalories: 80,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    dailyRef.update({
      waterMl: 1500,
      steps: 7100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mismatched dateKey in document vs path
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-15").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      steps: 100,
      waterMl: 0,
      manualActiveMinutes: 0,
      manualCalories: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // WeightLog create & list
  const weightCol = aliceDb.collection("users").doc(ALICE_UID).collection("weightLogs");
  await assertSucceeds(
    weightCol.doc("wt_1").set({
      userId: ALICE_UID,
      weightKg: 68.4,
      dateKey: "2026-12-14",
      note: "Morning weigh-in",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(weightCol.get());

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("weightLogs").get());
});
