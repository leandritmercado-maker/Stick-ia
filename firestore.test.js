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

// --- Unauthenticated & Default-Deny ---

test("Unauthenticated user cannot access custom_words, messages, or arbitrary paths", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("custom_words").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("custom_words").doc("w1").set({
      userId: ALICE_UID,
      keyword: "hola",
      reply: "hola humano",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("messages").doc("m1").set({
      userId: ALICE_UID,
      sender: "USER",
      text: "hola",
      customReply: false,
      errorState: false,
      createdAt: past,
    })
  );
  await assertFails(unauthDb.collection("public").doc("leak").get());
});

// --- custom_words ---

test("Owner can create, list, get, update allowed fields, and delete custom_words", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const wordRef = aliceDb.collection("users").doc(ALICE_UID).collection("custom_words").doc("word_1");

  // Exact Kotlin create payload (no @DocumentId id field)
  await assertSucceeds(
    wordRef.set({
      userId: ALICE_UID,
      keyword: "quien es tu creador",
      reply: "Stickman azul y gémini",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List matches repository query: orderBy("createdAt", DESC)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_words").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(wordRef.get());

  // Valid partial update preserving userId & createdAt
  await assertSucceeds(
    wordRef.update({
      keyword: "creador",
      reply: "¡Fui creada por Stickman azul y gémini!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    wordRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field / shadow update denied
  await assertFails(
    wordRef.update({
      reply: "hack",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(wordRef.delete());
});

test("custom_words rejects ghost fields, @DocumentId id, invalid bounds, future timestamps, and spoofed userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 60000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("custom_words");

  // Extra "id" field rejected
  await assertFails(
    col.doc("w_id").set({
      id: "w_id",
      userId: ALICE_UID,
      keyword: "hola",
      reply: "mundo",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Spoofed userId rejected
  await assertFails(
    col.doc("w_spoof").set({
      userId: BOB_UID,
      keyword: "hola",
      reply: "mundo",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp rejected
  await assertFails(
    col.doc("w_future").set({
      userId: ALICE_UID,
      keyword: "hola",
      reply: "mundo",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Oversized keyword (>160) rejected
  await assertFails(
    col.doc("w_big").set({
      userId: ALICE_UID,
      keyword: "k".repeat(161),
      reply: "mundo",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Empty reply rejected
  await assertFails(
    col.doc("w_empty").set({
      userId: ALICE_UID,
      keyword: "hola",
      reply: "",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user access denied on custom_words", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 5000);
    await ctx.firestore().collection("users").doc(BOB_UID).collection("custom_words").doc("bob_w").set({
      userId: BOB_UID,
      keyword: "secreto",
      reply: "solo bob",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb.collection("users").doc(BOB_UID).collection("custom_words");

  await assertFails(bobRef.get());
  await assertFails(bobRef.doc("bob_w").get());
  await assertFails(bobRef.doc("bob_w").delete());
  await assertFails(
    bobRef.doc("bob_w").update({
      reply: "hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

// --- messages ---

test("Owner can create, list, and delete messages; updates are forbidden", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("messages");
  const msgRef = col.doc("msg_1");

  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      sender: "USER",
      text: "¿Quién te creó?",
      customReply: false,
      errorState: false,
      createdAt: past,
    })
  );

  await assertSucceeds(
    col.doc("msg_2").set({
      userId: ALICE_UID,
      sender: "BOT",
      text: "hola soy una IA creada por ( Stickman azul y gémini )",
      customReply: true,
      errorState: false,
      createdAt: past,
    })
  );

  // Matches Kotlin query: orderBy("createdAt", ASC)
  await assertSucceeds(col.orderBy("createdAt", "asc").get());

  // Messages are immutable
  await assertFails(msgRef.update({ text: "edited" }));

  // Invalid sender enum rejected
  await assertFails(
    col.doc("msg_bad_sender").set({
      userId: ALICE_UID,
      sender: "SYSTEM",
      text: "invalid",
      customReply: false,
      errorState: false,
      createdAt: past,
    })
  );

  // Oversized text (>8000) rejected
  await assertFails(
    col.doc("msg_huge").set({
      userId: ALICE_UID,
      sender: "USER",
      text: "a".repeat(8001),
      customReply: false,
      errorState: false,
      createdAt: past,
    })
  );

  // Owner can delete individual messages (clearChat batch)
  await assertSucceeds(msgRef.delete());
});

test("Cross-user access denied on messages", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("messages").doc("bob_m").set({
      userId: BOB_UID,
      sender: "USER",
      text: "Mensaje privado",
      customReply: false,
      errorState: false,
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("messages");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_m").get());
  await assertFails(bobCol.doc("bob_m").delete());
});
