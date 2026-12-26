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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any JARVIS collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("todos").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("todos").doc("t1").set({
      userId: ALICE_UID,
      title: "Sneaky task",
      priority: 1,
      done: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, list, partially update, and delete todos matching Kotlin payload", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const ref = alice.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      title: "Calibrate arc reactor",
      notes: "Check output voltage",
      priority: 2,
      done: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("todos").get());
  await assertSucceeds(ref.update({ done: true, updatedAt: updated }));

  // Reject ghost field & future timestamp & @DocumentId 'id' leak
  await assertFails(ref.update({ ghost: true, updatedAt: updated }));
  await assertFails(ref.update({ updatedAt: new Date(Date.now() + 60000) }));
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("todos").doc("todo_2").set({
      id: "todo_2",
      userId: ALICE_UID,
      title: "Bad ID field",
      priority: 1,
      done: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.delete());
});

test("Cross-user access is denied across subcollections", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("notes").doc("note_1").set({
      userId: BOB_UID,
      title: "Secret Note",
      content: "Private",
      tag: "General",
      createdAt: created,
      updatedAt: created,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).collection("notes").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("notes").doc("note_1").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("notes").doc("note_1").delete());
});

test("Calendar, Notes, Memories, History, and Hermes profile payloads validate cleanly", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const base = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    base.collection("calendar").doc("ev_1").set({
      userId: ALICE_UID,
      title: "Lab Review",
      dateTimeLabel: "Tomorrow 10:00 AM",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    base.collection("notes").doc("n_1").set({
      userId: ALICE_UID,
      title: "Architecture",
      content: "Kotlin + Compose + Firebase",
      tag: "Dev",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    base.collection("memories").doc("m_1").set({
      userId: ALICE_UID,
      fact: "Prefers concise tactical briefings",
      category: "Preference",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    base.collection("history").doc("h_1").set({
      userId: ALICE_UID,
      prompt: "Run diagnostics",
      mode: "JARVIS",
      status: "COMPLETED",
      stepCount: 2,
      logs: ["User: Run diagnostics", "Assistant: Nominal"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    base.collection("history").doc("h_bad").set({
      userId: ALICE_UID,
      prompt: "Bad mode",
      mode: "INVALID",
      status: "COMPLETED",
      stepCount: 0,
      logs: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    base.collection("profile").doc("hermes").set({
      userId: ALICE_UID,
      soulMd: "# SOUL",
      userMd: "# USER",
      agentMd: "# AGENT",
      userName: "Sir",
      archetype: "butler",
      createdAt: now,
      updatedAt: now,
    })
  );
});
