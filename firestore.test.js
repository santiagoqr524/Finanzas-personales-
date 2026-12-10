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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEntryPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    concept: "Arriendo Apartamento",
    amountCop: 1850000,
    type: "GASTO",
    category: "CASA",
    payDay: 1,
    year: 2026,
    month: 12,
    completed: false,
    recurring: true,
    notes: "Transferencia bancaria",
    templateId: "tpl_arriendo",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTemplatePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    concept: "Cuota Crédito Vehículo",
    amountCop: 920000,
    type: "GASTO",
    category: "CREDITO",
    payDay: 15,
    notes: "Débito automático",
    active: true,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("entries").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("entry_1")
      .set(validEntryPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid Kotlin entry create, partial update (Realizado & edit), list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const entriesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("entries");

  // Create profile doc
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        initialized: true,
        createdAt: new Date(Date.now() - 2000),
        updatedAt: new Date(Date.now() - 2000),
      })
  );

  // Create entry
  await assertSucceeds(
    entriesCol.doc("entry_1").set(validEntryPayload(ALICE_UID))
  );

  // Partial update: toggle Realizado (completed)
  await assertSucceeds(
    entriesCol.doc("entry_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial update: edit concept, amountCop, payDay 30, notes
  await assertSucceeds(
    entriesCol.doc("entry_1").update({
      concept: "Tarjeta de Crédito",
      amountCop: 640000,
      category: "CREDITO",
      payDay: 30,
      notes: "Cuota variable diciembre",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // List query matching Kotlin observeEntries(userId)
  await assertSucceeds(entriesCol.where("year", "==", 2026).get());
  await assertSucceeds(entriesCol.get());

  // Delete entry
  await assertSucceeds(entriesCol.doc("entry_1").delete());
});

test("Authenticated owner: valid template create, partial update, and list succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tplCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("templates");

  await assertSucceeds(
    tplCol.doc("tpl_1").set(validTemplatePayload(ALICE_UID))
  );
  await assertSucceeds(
    tplCol.doc("tpl_1").update({
      amountCop: 950000,
      active: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(tplCol.get());
});

test("Security bounds: reject @DocumentId 'id' field, immutable field tampering, future timestamps, and invalid category/payDay", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const entriesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("entries");

  // Reject ghost 'id' field
  await assertFails(
    entriesCol.doc("entry_bad_id").set(validEntryPayload(ALICE_UID, { id: "entry_bad_id" }))
  );

  // Reject invalid category
  await assertFails(
    entriesCol.doc("entry_bad_cat").set(validEntryPayload(ALICE_UID, { category: "OTRO" }))
  );

  // Reject invalid payDay (must be 1, 15, or 30)
  await assertFails(
    entriesCol.doc("entry_bad_day").set(validEntryPayload(ALICE_UID, { payDay: 10 }))
  );

  // Reject negative/zero amount
  await assertFails(
    entriesCol.doc("entry_bad_amt").set(validEntryPayload(ALICE_UID, { amountCop: 0 }))
  );

  // Reject future timestamp
  await assertFails(
    entriesCol
      .doc("entry_future_ts")
      .set(validEntryPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Valid create followed by immutable createdAt/userId update rejection
  await assertSucceeds(
    entriesCol.doc("entry_ok").set(validEntryPayload(ALICE_UID))
  );
  await assertFails(
    entriesCol.doc("entry_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    entriesCol.doc("entry_ok").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const bobDb = context.firestore();
    await bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("entries")
      .doc("bob_entry")
      .set(validEntryPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobEntries = aliceDb
    .collection("users")
    .doc(BOB_UID)
    .collection("entries");

  await assertFails(bobEntries.doc("bob_entry").get());
  await assertFails(bobEntries.get());
  await assertFails(
    bobEntries.doc("hijack").set(validEntryPayload(ALICE_UID))
  );
  await assertFails(
    bobEntries.doc("bob_entry").update({
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobEntries.doc("bob_entry").delete());
});
