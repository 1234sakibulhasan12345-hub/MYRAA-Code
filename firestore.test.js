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

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "Hack",
      description: "",
      templateType: "BLANK",
      entryFile: "index.html",
      fileCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage own UserProfile; cross-user and extra keys rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      language: "en",
      themeMode: "cyber_dark",
      selectedModel: "claude-sonnet-4-20250514",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "bn",
      themeMode: "violet_pulse",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijack",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable field mutation blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Shadow field injection blocked
  await assertFails(
    aliceDb.collection("users").doc("alice_shadow").set({
      userId: "alice_shadow",
      displayName: "Shadow",
      language: "en",
      themeMode: "cyber_dark",
      selectedModel: "",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List users denied
  await assertFails(aliceDb.collection("users").get());
});

test("Owner can CRUD projects and files; path traversal and @DocumentId key rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "My Portfolio",
      description: "Responsive neon portfolio",
      templateType: "PORTFOLIO",
      entryFile: "index.html",
      fileCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial project update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      name: "My Neon Portfolio",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Empty list & non-empty list succeed for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Bob cannot list or read Alice's projects
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create project file
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("files")
      .doc("file_index")
      .set({
        userId: ALICE_UID,
        projectId: "proj_1",
        path: "index.html",
        language: "html",
        content: "<!doctype html><html><body>Hello</body></html>",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject path traversal
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("files")
      .doc("file_bad")
      .set({
        userId: ALICE_UID,
        projectId: "proj_1",
        path: "../secrets.env",
        language: "plaintext",
        content: "bad",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad").set({
      id: "proj_bad",
      userId: ALICE_UID,
      name: "Bad",
      description: "",
      templateType: "BLANK",
      entryFile: "index.html",
      fileCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update file content
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("files")
      .doc("file_index")
      .update({
        content: "<!doctype html><html><body>Updated</body></html>",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("files")
      .doc("file_future")
      .set({
        userId: ALICE_UID,
        projectId: "proj_1",
        path: "app.js",
        language: "javascript",
        content: "console.log(1);",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("Owner can manage conversations and immutable messages; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Landing page help",
      model: "claude-sonnet-4-20250514",
      projectId: "proj_1",
      language: "bn",
      messageCount: 1,
      lastMessagePreview: "Build a hero section",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        conversationId: "conv_1",
        role: "user",
        content: "Build a hero section",
        actionType: "generate",
        model: "claude-sonnet-4-20250514",
        inputTokens: 0,
        outputTokens: 0,
        createdAt: created,
      })
  );

  // Messages are immutable (update denied)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .update({
        content: "Tampered",
      })
  );

  // Bob denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );

  // Owner can delete own message and conversation
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
});
