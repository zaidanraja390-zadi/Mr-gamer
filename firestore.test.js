const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_survivor_123";
const BOB_UID = "bob_survivor_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, nowOffsetMs = 1000) {
  const ts = new Date(Date.now() - nowOffsetMs);
  return {
    userId: uid,
    callsign: "BlazeAlpha",
    rankPoints: 1000,
    gold: 1500,
    diamonds: 120,
    xp: 0,
    level: 1,
    equippedCharacterId: "pulse",
    equippedWeaponId: "m4a1",
    unlockedCharacters: ["pulse"],
    unlockedSkins: ["m4a1_blaze"],
    equippedSkins: ["m4a1:m4a1_blaze"],
    totalMatches: 0,
    totalBooyahs: 0,
    totalKills: 0,
    totalDamage: 0,
    claimedPassTiers: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMatchPayload(nowOffsetMs = 1000) {
  return {
    mode: "BR",
    squadType: "SQUAD",
    characterId: "pulse",
    placement: 1,
    kills: 7,
    damage: 1420,
    survivalSeconds: 245,
    rpDelta: 68,
    goldEarned: 520,
    xpEarned: 390,
    booyah: true,
    createdAt: new Date(Date.now() - nowOffsetMs),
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

test("Unauthenticated users cannot read or write survivor profiles or matches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );
});

test("Owner can create valid SurvivorProfile and perform allowlisted partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Action 1: Update callsign
  await assertSucceeds(
    profileRef.update({
      callsign: "ApexKael",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 2: Unlock character & equip
  await assertSucceeds(
    profileRef.update({
      gold: 0,
      unlockedCharacters: ["pulse", "valkyrie"],
      equippedCharacterId: "valkyrie",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Action 4: Record match progression
  await assertSucceeds(
    profileRef.update({
      rankPoints: 1068,
      gold: 520,
      xp: 390,
      level: 1,
      totalMatches: 1,
      totalBooyahs: 1,
      totalKills: 7,
      totalDamage: 1420,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Rejects ghost fields, immutable createdAt/userId tampering, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Ghost field rejected
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Future timestamp rejected
  await assertFails(
    profileRef.update({
      callsign: "FutureBot",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // @DocumentId 'id' field rejected on create
  const badPayload = { ...validProfilePayload(BOB_UID), id: BOB_UID };
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(badPayload));
});

test("Cross-user isolation blocks reading or modifying another survivor's profile or matches", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, 5000));
    await adminDb
      .collection("users")
      .doc(BOB_UID)
      .collection("matches")
      .doc("match_1")
      .set(validMatchPayload(5000));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ callsign: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("matches").get()
  );
});

test("Owner can create and query immutable MatchRecords in subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const matchesCol = aliceDb.collection("users").doc(ALICE_UID).collection("matches");

  await assertSucceeds(matchesCol.doc("match_001").set(validMatchPayload()));

  // Matches Kotlin repository query: orderBy("createdAt", DESC).limit(25)
  await assertSucceeds(matchesCol.orderBy("createdAt", "desc").limit(25).get());

  // Updates to match history must be rejected (immutable)
  await assertFails(matchesCol.doc("match_001").update({ kills: 29 }));
});
