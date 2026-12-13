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
const ADMIN_UID = "admin_owner";
const ADMIN_EMAIL = "syaputraherman38@gmail.com";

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

test("Unauthenticated user cannot read or write dramas, users, or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("dramas").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("transactions").get());
});

test("User profile isolation & anti-VIP self-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice cannot create her own profile directly with MONTHLY VIP
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      vipTier: "MONTHLY",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates FREE profile validly (with phoneNumber)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      phoneNumber: "+6281234567890",
      vipTier: "FREE",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-upgrade vipTier via update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      vipTier: "YEARLY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or list Alice's PII
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Server-side VIP episode stream gating blocks FREE users and allows active VIP users", async () => {
  const futureVip = new Date(Date.now() + 86400000);
  const past = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Free",
      email: "alice@example.com",
      vipTier: "FREE",
      accountStatus: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob VIP",
      email: "bob@example.com",
      vipTier: "MONTHLY",
      vipExpiresAt: futureVip,
      accountStatus: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("dramas").doc("drama_1").collection("episodes").doc("ep_1").set({
      dramaId: "drama_1",
      episodeNumber: 1,
      title: "Episode 1 Gratis",
      thumbnailKey: "img_hero_imperial",
      durationSeconds: 1800,
      vipOnly: false,
      freePreview: true,
      downloadAllowed: false,
      hasVideoSource: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("dramas").doc("drama_1").collection("episodes").doc("ep_1").collection("streams").doc("primary").set({
      episodeId: "ep_1",
      hlsUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      qualities: ["360P", "720P", "1080P"],
      providerName: "demo",
      updatedAt: past,
    });
    await db.collection("dramas").doc("drama_1").collection("episodes").doc("ep_5").set({
      dramaId: "drama_1",
      episodeNumber: 5,
      title: "Episode 5 VIP",
      thumbnailKey: "img_hero_imperial",
      durationSeconds: 1800,
      vipOnly: true,
      freePreview: false,
      downloadAllowed: false,
      hasVideoSource: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("dramas").doc("drama_1").collection("episodes").doc("ep_5").collection("streams").doc("primary").set({
      episodeId: "ep_5",
      hlsUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      qualities: ["720P", "1080P"],
      providerName: "demo",
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Free user can access ep_1 stream, CANNOT access VIP ep_5 stream
  await assertSucceeds(aliceDb.collection("dramas").doc("drama_1").collection("episodes").doc("ep_1").collection("streams").doc("primary").get());
  await assertFails(aliceDb.collection("dramas").doc("drama_1").collection("episodes").doc("ep_5").collection("streams").doc("primary").get());

  // Active VIP user can access VIP ep_5 stream
  await assertSucceeds(bobDb.collection("dramas").doc("drama_1").collection("episodes").doc("ep_5").collection("streams").doc("primary").get());
});

test("WhatsApp transaction rules prevent fake prices, self-approval, and double-approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Reject tampered price
  await assertFails(
    aliceDb.collection("transactions").doc("tx_bad").set({
      transactionCode: "FD-1001",
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      planId: "YEARLY",
      planName: "Paket Tahunan",
      amountIdr: 1000,
      durationDays: 365,
      status: "MENUNGGU_PEMBAYARAN",
      whatsappSent: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid create
  await assertSucceeds(
    aliceDb.collection("transactions").doc("tx_1").set({
      transactionCode: "FD-1002",
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      planId: "MONTHLY",
      planName: "Paket Bulanan",
      amountIdr: 250000,
      durationDays: 30,
      status: "MENUNGGU_PEMBAYARAN",
      whatsappSent: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // User cannot self-approve to BERHASIL
  await assertFails(
    aliceDb.collection("transactions").doc("tx_1").update({
      status: "BERHASIL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User submits WhatsApp confirmation / proof -> MENUNGGU_VERIFIKASI
  await assertSucceeds(
    aliceDb.collection("transactions").doc("tx_1").update({
      status: "MENUNGGU_VERIFIKASI",
      whatsappSent: true,
      proofNote: "Transfer BCA Rp250.000",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Admin approves once -> BERHASIL
  await assertSucceeds(
    adminDb.collection("transactions").doc("tx_1").update({
      status: "BERHASIL",
      verifiedBy: ADMIN_EMAIL,
      verifiedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot approve twice (terminal state lock)
  await assertFails(
    adminDb.collection("transactions").doc("tx_1").update({
      status: "BERHASIL",
      verifiedBy: ADMIN_EMAIL,
      verifiedAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Filtered query succeeds, unfiltered query fails for regular user
  await assertSucceeds(aliceDb.collection("transactions").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("transactions").get());
});
