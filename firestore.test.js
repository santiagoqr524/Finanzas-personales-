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
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_456";
const BOB_EMAIL = "bob@example.com";
const CHARLIE_UID = "charlie_789";
const CHARLIE_EMAIL = "charlie@example.com";
const HOUSEHOLD_ID = ALICE_UID;

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validHouseholdPayload(memberEmails = [ALICE_EMAIL], overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: ALICE_UID,
    ownerEmail: ALICE_EMAIL,
    name: "Nido Familiar",
    memberUids: [ALICE_UID],
    memberEmails,
    payDaysCount: 2,
    payDays: [1, 15],
    initialized: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCategoryPayload(memberEmails = [ALICE_EMAIL], overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    householdId: HOUSEHOLD_ID,
    memberEmails,
    name: "Educación",
    colorHex: "#6366F1",
    type: "GASTO",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validEntryPayload(createdByUid = ALICE_UID, memberEmails = [ALICE_EMAIL], overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    householdId: HOUSEHOLD_ID,
    memberEmails,
    createdByUid,
    concept: "Colegio",
    amountCop: 780000,
    type: "GASTO",
    categoryId: "cat_educacion",
    categoryName: "Educación",
    categoryColorHex: "#6366F1",
    payDay: 8,
    year: 2026,
    month: 12,
    completed: false,
    recurring: true,
    notes: "Pago mensual",
    templateId: "",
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

test("Unauthenticated and unverified-email users: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("households").doc(HOUSEHOLD_ID).get());
  await assertFails(
    unauthDb.collection("households").doc(HOUSEHOLD_ID).set(validHouseholdPayload())
  );

  // Email spoofing test: matching email but email_verified = false must fail
  const spoofDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("households").doc(HOUSEHOLD_ID).set(validHouseholdPayload())
  );
});

test("Owner can create household, custom categories, flexible pay days (1,2,4), and entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  const hhRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);
  await assertSucceeds(hhRef.set(validHouseholdPayload()));

  // Update payDays to 4 days per month
  await assertSucceeds(
    hhRef.update({
      payDaysCount: 4,
      payDays: [1, 8, 15, 22],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create and delete custom category
  const catRef = hhRef.collection("categories").doc("cat_educacion");
  await assertSucceeds(catRef.set(validCategoryPayload()));
  await assertSucceeds(
    hhRef.collection("categories").where("memberEmails", "array-contains", ALICE_EMAIL).get()
  );

  // Create entry with payDay 8 and toggle Realizado
  const entryRef = hhRef.collection("entries").doc("entry_1");
  await assertSucceeds(entryRef.set(validEntryPayload()));
  await assertSucceeds(
    entryRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    hhRef.collection("entries").where("memberEmails", "array-contains", ALICE_EMAIL).get()
  );

  // Delete category
  await assertSucceeds(catRef.delete());
});

test("Shared finances: invited spouse email can read, create, and update Realizado; outsider cannot", async () => {
  const sharedEmails = [ALICE_EMAIL, BOB_EMAIL];
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  const hhRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);
  await assertSucceeds(hhRef.set(validHouseholdPayload(sharedEmails)));
  await assertSucceeds(
    hhRef.collection("entries").doc("entry_shared").set(validEntryPayload(ALICE_UID, sharedEmails))
  );

  // Spouse Bob (invited by email) reads and toggles Realizado
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();
  const bobHhQuery = bobDb.collection("households").where("memberEmails", "array-contains", BOB_EMAIL);
  await assertSucceeds(bobHhQuery.get());

  const bobEntries = bobDb.collection("households").doc(HOUSEHOLD_ID).collection("entries");
  await assertSucceeds(bobEntries.where("memberEmails", "array-contains", BOB_EMAIL).get());
  await assertSucceeds(
    bobEntries.doc("entry_shared").update({
      completed: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    bobEntries.doc("entry_by_bob").set(validEntryPayload(BOB_UID, sharedEmails))
  );

  // Outsider Charlie cannot list, read, or mutate
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID, {
    email: CHARLIE_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(charlieDb.collection("households").doc(HOUSEHOLD_ID).get());
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("entries").doc("entry_shared").get()
  );
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("entries").get()
  );
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("entries").where("memberEmails", "array-contains", ALICE_EMAIL).get()
  );
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("entries").doc("entry_shared").update({
      completed: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Validation rejects invalid payDaysCount (3), invalid payDay (35), invalid colorHex, or ghost id", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const hhRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);
  await assertSucceeds(hhRef.set(validHouseholdPayload()));

  await assertFails(
    hhRef.update({
      payDaysCount: 3,
      payDays: [1, 10, 20],
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    hhRef.collection("categories").doc("bad_color").set(validCategoryPayload([ALICE_EMAIL], { colorHex: "red" }))
  );
  await assertFails(
    hhRef.collection("entries").doc("bad_day").set(validEntryPayload(ALICE_UID, [ALICE_EMAIL], { payDay: 35 }))
  );
  await assertFails(
    hhRef.collection("entries").doc("ghost_id").set(validEntryPayload(ALICE_UID, [ALICE_EMAIL], { id: "ghost_id" }))
  );
});
