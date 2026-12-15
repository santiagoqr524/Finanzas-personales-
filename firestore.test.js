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

test("First-time Google onboarding: get() non-existent personal household succeeds, outsider get() fails, batch seeding & per-user isolation work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();

  // Brand-new user checks if their own personal household exists BEFORE it has been created
  const aliceHhRef = aliceDb.collection("households").doc(ALICE_UID);
  const initialSnap = await assertSucceeds(aliceHhRef.get());
  if (initialSnap.exists) {
    throw new Error("Expected initial personal household snapshot not to exist yet");
  }

  // Another user must NOT be able to probe Alice's non-existent household
  await assertFails(bobDb.collection("households").doc(ALICE_UID).get());

  // Step 1: Create Alice's personal household
  await assertSucceeds(aliceHhRef.set(validHouseholdPayload([ALICE_EMAIL])));

  // Step 2: Seed default categories + recurring templates + initial entries in a single batch (matching app & web)
  const now = new Date(Date.now() - 1000);
  const batch = aliceDb.batch();
  const catSeeds = [
    ["cat_credito", "Crédito", "#9B72CF", "GASTO"],
    ["cat_mercado", "Mercado", "#F4C430", "GASTO"],
    ["cat_casa", "Casa", "#F28C28", "GASTO"],
    ["cat_ahorro", "Ahorro", "#3B82F6", "GASTO"],
    ["cat_abonos", "Abonos a Capital", "#8B5A2B", "GASTO"],
    ["cat_ajuste", "Ajuste de gastos pequeños", "#E54868", "GASTO"],
    ["cat_inv", "Inversiones", "#20B2AA", "GASTO"],
    ["cat_ingresos", "Ingresos", "#2EA874", "INGRESO"],
  ];
  for (const [id, name, colorHex, type] of catSeeds) {
    batch.set(aliceHhRef.collection("categories").doc(id), {
      householdId: ALICE_UID,
      memberEmails: [ALICE_EMAIL],
      name,
      colorHex,
      type,
      createdAt: now,
      updatedAt: now,
    });
  }
  const tplRef = aliceHhRef.collection("templates").doc("tpl_arriendo");
  batch.set(tplRef, {
    householdId: ALICE_UID,
    memberEmails: [ALICE_EMAIL],
    concept: "Arriendo / Vivienda",
    amountCop: 1450000,
    type: "GASTO",
    categoryId: "cat_casa",
    categoryName: "Casa",
    categoryColorHex: "#F28C28",
    payDay: 1,
    notes: "",
    active: true,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceHhRef.collection("entries").doc("entry_arriendo"), {
    householdId: ALICE_UID,
    memberEmails: [ALICE_EMAIL],
    createdByUid: ALICE_UID,
    concept: "Arriendo / Vivienda",
    amountCop: 1450000,
    type: "GASTO",
    categoryId: "cat_casa",
    categoryName: "Casa",
    categoryColorHex: "#F28C28",
    payDay: 1,
    year: 2026,
    month: 12,
    completed: false,
    recurring: true,
    notes: "",
    templateId: "tpl_arriendo",
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Verify Alice can query all her personal collections and missing template get() check works
  await assertSucceeds(aliceDb.collection("households").where("memberEmails", "array-contains", ALICE_EMAIL).get());
  await assertSucceeds(aliceHhRef.collection("categories").where("memberEmails", "array-contains", ALICE_EMAIL).get());
  await assertSucceeds(aliceHhRef.collection("entries").where("memberEmails", "array-contains", ALICE_EMAIL).get());
  await assertSucceeds(aliceHhRef.collection("templates").where("memberEmails", "array-contains", ALICE_EMAIL).get());
  await assertSucceeds(aliceHhRef.collection("templates").doc("missing_tpl").get());

  // Bob creates his own completely separate personal household
  const bobHhRef = bobDb.collection("households").doc(BOB_UID);
  await assertSucceeds(bobHhRef.get());
  await assertSucceeds(
    bobHhRef.set(
      validHouseholdPayload([BOB_EMAIL], {
        ownerId: BOB_UID,
        ownerEmail: BOB_EMAIL,
        memberUids: [BOB_UID],
      })
    )
  );

  // Neither Alice nor Bob sees the other's personal data
  const bobVisibleHouseholds = await assertSucceeds(
    bobDb.collection("households").where("memberEmails", "array-contains", BOB_EMAIL).get()
  );
  if (bobVisibleHouseholds.size !== 1 || bobVisibleHouseholds.docs[0].id !== BOB_UID) {
    throw new Error("Expected Bob to see only his own personal household");
  }
  await assertFails(bobDb.collection("households").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("households").doc(ALICE_UID).collection("entries").get());
  await assertFails(bobDb.collection("households").doc(ALICE_UID).collection("entries").where("memberEmails", "array-contains", ALICE_EMAIL).get());
  const bobEntriesOnAlice = await assertSucceeds(
    bobDb.collection("households").doc(ALICE_UID).collection("entries").where("memberEmails", "array-contains", BOB_EMAIL).get()
  );
  if (bobEntriesOnAlice.size !== 0) {
    throw new Error("Expected Bob to see 0 of Alice's entries before sharing");
  }
  await assertFails(aliceDb.collection("households").doc(BOB_UID).get());
});

test("Credits subcollection: owner & shared member can manage credits, Column N abonos, link toggle, while outsider & invalid payloads fail", async () => {
  const sharedEmails = [ALICE_EMAIL, BOB_EMAIL];
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID, {
    email: CHARLIE_EMAIL,
    email_verified: true,
  }).firestore();

  const hhRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);
  await assertSucceeds(hhRef.set(validHouseholdPayload(sharedEmails)));

  const now = new Date(Date.now() - 1000);
  const creditRef = hhRef.collection("credits").doc("cred_1");
  await assertSucceeds(
    creditRef.set({
      householdId: HOUSEHOLD_ID,
      memberEmails: sharedEmails,
      createdByUid: ALICE_UID,
      name: "Crédito Vehículo",
      principalBalanceCop: 28000000,
      originalPrincipalCop: 35000000,
      eaRatePercent: 15.2,
      totalInstallmentCop: 1120000,
      insuranceCop: 45000,
      knownTermInstallments: 36,
      nextDueYear: 2027,
      nextDueMonth: 1,
      nextDueDay: 15,
      simExtraSingleCop: 1500000,
      simExtraSingleInstallment: 2,
      simExtraMonthlyCop: 200000,
      realExtraPayments: { "1": 500000 },
      paidInstallments: { "1": true },
      linkToMonthlyLists: true,
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Linked monthly entry referencing cred_1 installment #2 succeeds and can be marked Realizado alongside paidInstallments
  await assertSucceeds(
    hhRef.collection("entries").doc("entry_cuota_2").set(
      validEntryPayload(ALICE_UID, sharedEmails, {
        concept: "Cuota #2: Crédito Vehículo",
        categoryId: "credito",
        categoryName: "Crédito",
        categoryColorHex: "#9B72CF",
        creditId: "cred_1",
        creditInstallmentNumber: 2,
      })
    )
  );

  // Legacy credit without knownTermInstallments or paidInstallments also succeeds (backwards compatibility)
  await assertSucceeds(
    hhRef.collection("credits").doc("cred_legacy").set({
      householdId: HOUSEHOLD_ID,
      memberEmails: sharedEmails,
      createdByUid: ALICE_UID,
      name: "Crédito Auto-Calculado",
      principalBalanceCop: 10000000,
      originalPrincipalCop: 10000000,
      eaRatePercent: 12.0,
      totalInstallmentCop: 450000,
      insuranceCop: 0,
      nextDueYear: 2027,
      nextDueMonth: 1,
      nextDueDay: 1,
      simExtraSingleCop: 0,
      simExtraSingleInstallment: 1,
      simExtraMonthlyCop: 0,
      realExtraPayments: {},
      linkToMonthlyLists: false,
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shared member Bob can list, toggle linkToMonthlyLists, update paidInstallments, knownTermInstallments, and record Column N real extra payment
  const bobCredits = bobDb.collection("households").doc(HOUSEHOLD_ID).collection("credits");
  await assertSucceeds(bobCredits.where("memberEmails", "array-contains", BOB_EMAIL).get());
  await assertSucceeds(
    bobCredits.doc("cred_1").update({
      knownTermInstallments: 0,
      paidInstallments: { "1": true, "2": true },
      realExtraPayments: { "1": 500000, "2": 350000 },
      linkToMonthlyLists: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Outsider Charlie cannot read, list, or mutate credits
  await assertFails(charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("credits").doc("cred_1").get());
  await assertFails(charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("credits").get());
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("credits").doc("cred_1").update({
      linkToMonthlyLists: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Validation rejects installment > 360, invalid knownTermInstallments, or invalid paidInstallments type
  await assertFails(
    creditRef.update({
      simExtraSingleInstallment: 400,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    creditRef.update({
      knownTermInstallments: 400,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    creditRef.update({
      knownTermInstallments: -1,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    creditRef.update({
      paidInstallments: ["1"],
      updatedAt: new Date(Date.now() - 100),
    })
  );
});


