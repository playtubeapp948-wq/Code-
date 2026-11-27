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

test("Unauthenticated user: cannot read or write user profiles or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "UnauthorizedApp",
      packageName: "com.test.unauth",
      language: "KOTLIN",
      template: "Empty Compose",
      minSdk: 24,
      targetSdk: 36,
      versionCode: 1,
      versionName: "1.0",
      dependencies: [],
      fileCount: 1,
      totalBytes: 120,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid user profile, project, file, and commit CRUD succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      preferredLanguage: "English",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "MyApp",
      packageName: "com.codespace.myapp",
      language: "KOTLIN",
      template: "Empty Compose Activity",
      folderGroup: "Android Apps",
      minSdk: 24,
      targetSdk: 36,
      versionCode: 1,
      versionName: "1.0.0",
      dependencies: ["androidx.compose.material3:material3"],
      fileCount: 1,
      totalBytes: 256,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      versionCode: 2,
      versionName: "1.0.1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("projects").doc("proj_1")
      .collection("files").doc("file_1")
      .set({
        userId: ALICE_UID,
        projectId: "proj_1",
        path: "app/src/main/java/MainActivity.kt",
        name: "MainActivity.kt",
        directory: false,
        language: "KOTLIN",
        content: "fun main() { println(\"Hello\") }",
        sizeBytes: 31,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("projects").doc("proj_1")
      .collection("commits").doc("commit_1")
      .set({
        userId: ALICE_UID,
        projectId: "proj_1",
        message: "Initial project setup",
        branch: "main",
        filesChanged: 1,
        summary: "Added MainActivity.kt",
        createdAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("Security bounds: reject cross-user access, @DocumentId id field, immutable createdAt changes, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_a").set({
      userId: ALICE_UID,
      name: "AliceApp",
      packageName: "com.alice.app",
      language: "KOTLIN",
      template: "Blank App",
      minSdk: 24,
      targetSdk: 36,
      versionCode: 1,
      versionName: "1.0",
      dependencies: [],
      fileCount: 0,
      totalBytes: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_a").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_b").set({
      id: "proj_b",
      userId: ALICE_UID,
      name: "BadIdField",
      packageName: "com.alice.bad",
      language: "KOTLIN",
      template: "Blank App",
      minSdk: 24,
      targetSdk: 36,
      versionCode: 1,
      versionName: "1.0",
      dependencies: [],
      fileCount: 0,
      totalBytes: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_c").set({
      userId: ALICE_UID,
      name: "FutureApp",
      packageName: "com.alice.future",
      language: "KOTLIN",
      template: "Blank App",
      minSdk: 24,
      targetSdk: 36,
      versionCode: 1,
      versionName: "1.0",
      dependencies: [],
      fileCount: 0,
      totalBytes: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_a").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
