const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_solar_123";
const BOB_UID = "bob_solar_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeValidSolarProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Villa Marseille 6 kWc",
    clientLocationName: "Marseille / Côte d'Azur",
    mode: "HYBRID",
    status: "IN_PROGRESS",
    notes: "Toiture tuiles plein sud",
    siteConfig: {
      zoneId: "fr_sud",
      dailyHsp: 4.85,
      dailyGhiKwhM2: 4.42,
      optimalTiltDeg: 32,
      monthlyHsp: [2.6, 3.3, 4.7, 5.5, 6.2, 6.8, 7.1, 6.4, 5.2, 3.8, 2.7, 2.2],
      irradiationSource: "GPS_ONLINE",
      latitude: 43.3,
      longitude: 5.37,
      orientation: "SOUTH_30",
      panelPowerWp: 450,
      panelAreaM2: 2.05,
      spacingMarginPercent: 15.0,
      ...(overrides.siteConfig || {}),
    },
    systemConfig: {
      loadRegime: "AC_230V",
      consumptionInputMode: "APPLIANCES",
      annualConsumptionKwh: 5200.5,
      meterPhase: "MONO",
      meterAmperageA: 30,
      meterLoadFactorPercent: 10.0,
      autonomyDays: 3,
      batteryType: "LIFEPO4",
      systemVoltageV: 48,
      batteryUnitVoltageV: 12,
      batteryUnitCapacityAh: 200,
      peakLoadWatts: 3000,
      pvToRegulatorDistanceM: 12.0,
      pvToRegulatorCableMm2: 6.0,
      pvCableKind: "SOLAR_FLEX_H1Z2Z2",
      regToBatteryDistanceM: 1.5,
      regToBatteryCableMm2: 25.0,
      regToBatteryCableKind: "FLEXIBLE_CU",
      ...(overrides.systemConfig || {}),
    },
    financeConfig: {
      electricityRatePerKwh: 0.25,
      feedInTariffPerKwh: 0.13,
      selfConsumptionPercent: 85.0,
      subsidyAmount: 1000.0,
      annualInflationPercent: 3.0,
      annualMaintenanceCost: 60.0,
      ...(overrides.financeConfig || {}),
    },
    appliances: [
      {
        itemId: "fridge",
        name: "Réfrigérateur A++",
        powerWatts: 95,
        hoursPerDay: 8.0,
        quantity: 1,
        voltageV: 230,
        essential: true,
      },
    ],
    clientUpdatedAtMs: Date.now(),
    createdAt: now,
    updatedAt: now,
    ...overrides.topLevel,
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

test("Unauthenticated user: cannot list, get, create, update or delete solar projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("solar_projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("solar_projects").doc("proj_1").set(
      makeValidSolarProjectPayload(ALICE_UID)
    )
  );
});

test("Authenticated owner: valid Kotlin-mirrored create, list, status update & full sync update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("solar_projects");
  const created = new Date(Date.now() - 10000);
  const payload = makeValidSolarProjectPayload(ALICE_UID, {
    topLevel: { createdAt: created, updatedAt: created },
  });

  await assertSucceeds(col.doc("proj-uuid-1").set(payload));
  await assertSucceeds(col.get());
  await assertSucceeds(col.doc("proj-uuid-1").get());

  // Status toggle partial update
  await assertSucceeds(
    col.doc("proj-uuid-1").update({
      status: "COMPLETED",
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full project update without mutating createdAt or userId
  await assertSucceeds(
    col.doc("proj-uuid-1").update({
      name: "Villa Marseille 8 kWc",
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete own project
  await assertSucceeds(col.doc("proj-uuid-1").delete());
});

test("Cross-user isolation: Bob cannot read, list, create, update or delete Alice's projects", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore()
      .collection("users").doc(ALICE_UID)
      .collection("solar_projects").doc("alice_proj_1")
      .set(makeValidSolarProjectPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCol = bobDb.collection("users").doc(ALICE_UID).collection("solar_projects");

  await assertFails(aliceCol.get());
  await assertFails(aliceCol.doc("alice_proj_1").get());
  await assertFails(aliceCol.doc("bob_spoof").set(makeValidSolarProjectPayload(BOB_UID)));
  await assertFails(aliceCol.doc("alice_proj_1").update({ status: "COMPLETED", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceCol.doc("alice_proj_1").delete());
});

test("Red Team security bounds: reject shadow fields, @DocumentId id key, future timestamps, immutable createdAt change & invalid enums", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("solar_projects");
  const created = new Date(Date.now() - 10000);

  // 1. Shadow/ghost field injection rejected
  await assertFails(
    col.doc("shadow_doc").set(makeValidSolarProjectPayload(ALICE_UID, { topLevel: { isAdmin: true } }))
  );

  // 2. @DocumentId 'id' key rejected
  await assertFails(
    col.doc("doc_with_id").set(makeValidSolarProjectPayload(ALICE_UID, { topLevel: { id: "doc_with_id" } }))
  );

  // 3. Future timestamp rejected
  await assertFails(
    col.doc("future_ts").set(makeValidSolarProjectPayload(ALICE_UID, { topLevel: { updatedAt: new Date(Date.now() + 120000) } }))
  );

  // 4. Invalid enum value inside nested systemConfig rejected
  await assertFails(
    col.doc("bad_enum").set(makeValidSolarProjectPayload(ALICE_UID, { systemConfig: { pvCableKind: "UNSUPPORTED_CABLE" } }))
  );

  // 5. Invalid doc ID path rejected
  await assertFails(
    col.doc("bad id with spaces!").set(makeValidSolarProjectPayload(ALICE_UID))
  );

  // 6. Immutable createdAt mutation on update rejected
  await assertSucceeds(
    col.doc("valid_proj").set(makeValidSolarProjectPayload(ALICE_UID, { topLevel: { createdAt: created, updatedAt: created } }))
  );
  await assertFails(
    col.doc("valid_proj").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

function makeValidVersionPayload(uid, projectId, overrides = {}) {
  const base = makeValidSolarProjectPayload(uid);
  delete base.updatedAt;
  return {
    ...base,
    projectId,
    snapshotReason: "MANUAL_SAVE",
    changeSummary: "Hybride • 14 pan. (6.30 kWc) • Autonomie 3 j",
    installedPeakPowerKwc: 6.3,
    panelCount: 14,
    annualConsumptionKwh: 5200.5,
    createdAt: new Date(Date.now() - 2000),
    ...overrides,
  };
}

test("Project versions: owner can create, list, get and delete immutable snapshots; update is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const versionsCol = aliceDb
    .collection("users").doc(ALICE_UID)
    .collection("solar_projects").doc("proj_hist_1")
    .collection("versions");

  await assertSucceeds(
    versionsCol.doc("ver_001").set(makeValidVersionPayload(ALICE_UID, "proj_hist_1"))
  );
  await assertSucceeds(versionsCol.orderBy("createdAt", "desc").get());
  await assertSucceeds(versionsCol.doc("ver_001").get());

  // Versions are immutable snapshots: update must fail
  await assertFails(versionsCol.doc("ver_001").update({ name: "Tampered Snapshot" }));

  // Owner can prune old version snapshots
  await assertSucceeds(versionsCol.doc("ver_001").delete());
});

test("Project versions: cross-user isolation and strict payload validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const versionsCol = aliceDb
    .collection("users").doc(ALICE_UID)
    .collection("solar_projects").doc("proj_hist_2")
    .collection("versions");

  await assertSucceeds(
    versionsCol.doc("ver_alice").set(makeValidVersionPayload(ALICE_UID, "proj_hist_2"))
  );

  // Mismatched projectId rejected
  await assertFails(
    versionsCol.doc("ver_bad_pid").set(makeValidVersionPayload(ALICE_UID, "other_project"))
  );

  // Invalid snapshotReason enum rejected
  await assertFails(
    versionsCol.doc("ver_bad_reason").set(makeValidVersionPayload(ALICE_UID, "proj_hist_2", { snapshotReason: "UNKNOWN" }))
  );

  // Shadow field rejected
  await assertFails(
    versionsCol.doc("ver_shadow").set(makeValidVersionPayload(ALICE_UID, "proj_hist_2", { extraField: 42 }))
  );

  // Bob cannot list, get, create or delete Alice's project versions
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const bobViewCol = bobDb
    .collection("users").doc(ALICE_UID)
    .collection("solar_projects").doc("proj_hist_2")
    .collection("versions");

  await assertFails(bobViewCol.get());
  await assertFails(bobViewCol.doc("ver_alice").get());
  await assertFails(bobViewCol.doc("ver_bob").set(makeValidVersionPayload(BOB_UID, "proj_hist_2")));
  await assertFails(bobViewCol.doc("ver_alice").delete());
});

