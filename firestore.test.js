const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_invest_123";
const BOB_UID = "bob_invest_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSimulationPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Reserva de Emergência 2027",
    notes: "Cenário conservador com aportes mensais",
    initialAmount: 10000.0,
    monthlyContribution: 500.0,
    termValue: 24,
    termUnit: "MONTHS",
    selicRate: 14.25,
    cdiRate: 14.15,
    ipcaRate: 4.5,
    trRate: 0.9,
    cdbCdiPercent: 110.0,
    cdbPrefixedRate: 14.5,
    cdbIpcaSpread: 7.2,
    lciLcaCdiPercent: 92.0,
    criCraIpcaSpread: 7.5,
    tesouroSelicSpread: 0.08,
    tesouroPrefixedRate: 14.2,
    tesouroIpcaSpread: 7.1,
    fundoDiAdminFee: 0.3,
    b3CustodyFee: 0.2,
    bestAssetName: "CRI / CRA (IPCA+)",
    bestNetAmount: 25420.5,
    totalInvested: 22000.0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated user cannot list, read, or write simulations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("simulations").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("simulations")
      .doc("sim_1")
      .set(validSimulationPayload(ALICE_UID))
  );
});

test("Authenticated owner can create, list, rename, and delete valid simulation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const colRef = aliceDb.collection("users").doc(ALICE_UID).collection("simulations");

  // Empty subcollection list must succeed (no existing() inspection in allow list)
  await assertSucceeds(colRef.get());

  // Create without optional notes key (mirrors Kotlin .filterValues { it != null })
  const payloadNoNotes = validSimulationPayload(ALICE_UID);
  delete payloadNoNotes.notes;
  await assertSucceeds(colRef.doc("sim_1").set(payloadNoNotes));

  // Create with optional notes key
  await assertSucceeds(colRef.doc("sim_2").set(validSimulationPayload(ALICE_UID)));

  // List ordered by updatedAt (mirrors Kotlin repository query)
  await assertSucceeds(colRef.orderBy("updatedAt", "desc").get());

  // Partial update: rename + notes
  await assertSucceeds(
    colRef.doc("sim_1").update({
      title: "Aposentadoria 10 Anos",
      notes: "Revisado com taxa BCB",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete own simulation
  await assertSucceeds(colRef.doc("sim_2").delete());
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's simulations", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("simulations")
      .doc("alice_sim")
      .set(validSimulationPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCol = bobDb.collection("users").doc(ALICE_UID).collection("simulations");

  await assertFails(aliceCol.get());
  await assertFails(aliceCol.doc("alice_sim").get());
  await assertFails(
    aliceCol.doc("alice_sim").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceCol.doc("alice_sim").delete());
  await assertFails(
    aliceCol.doc("spoof_sim").set(validSimulationPayload(BOB_UID))
  );
});

test("Rejects shadow fields, @DocumentId 'id' key, tampered timestamps, immutable mutations, and invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const colRef = aliceDb.collection("users").doc(ALICE_UID).collection("simulations");

  // Reject unexpected @DocumentId 'id' field
  await assertFails(
    colRef.doc("sim_bad_id").set(validSimulationPayload(ALICE_UID, { id: "sim_bad_id" }))
  );

  // Reject ghost / shadow field
  await assertFails(
    colRef.doc("sim_ghost").set(validSimulationPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    colRef
      .doc("sim_future")
      .set(validSimulationPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid termUnit enum
  await assertFails(
    colRef.doc("sim_enum").set(validSimulationPayload(ALICE_UID, { termUnit: "DECADES" }))
  );

  // Reject oversized title (> 80 chars)
  await assertFails(
    colRef.doc("sim_long").set(validSimulationPayload(ALICE_UID, { title: "A".repeat(81) }))
  );

  // Create valid doc then reject immutable createdAt / userId update
  await assertSucceeds(colRef.doc("sim_immut").set(validSimulationPayload(ALICE_UID)));
  await assertFails(
    colRef.doc("sim_immut").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    colRef.doc("sim_immut").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
