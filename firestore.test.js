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

function validProjectPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    title: "Neon Fog Ghost",
    imageThumbBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD",
    imageWidth: 1080,
    imageHeight: 1920,
    userPrompt: "Hantu bergerak perlahan mendekati kamera dengan kabut tebal.",
    professionalPrompt: "Slow dolly push-in on ghostly figure emerging through dense volumetric fog.",
    style: "Horror",
    aspectRatio: "9:16",
    durationSeconds: 8,
    resolution: "1080p",
    quality: "High Quality",
    audioMode: "Ambient Sound",
    providerId: "gemini_omni",
    modelName: "gemini-omni-1.2-flash",
    status: "DRAFT",
    analysisSummary: "Dark corridor with silhouetted apparition and mist.",
    motionPlanSummary: "Slow Push In + Moving Fog + Character Drift.",
    revisionCount: 0,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write projects, logs, or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set({
      userId: ALICE_UID,
      level: "INFO",
      source: "GEMINI_AI",
      modelName: "gemini-4-hydrogen",
      message: "Analysis complete",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, partial update, and delete project; immutable and ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());

  // Valid partial update (e.g., generation completed + revision)
  await assertSucceeds(
    projRef.update({
      status: "COMPLETED",
      videoUri: "https://example.com/render.mp4",
      revisionCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject createdAt tampering
  await assertFails(
    projRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject ghost field & @DocumentId 'id' injection on create
  const badPayload = validProjectPayload(ALICE_UID);
  badPayload.id = "proj_2";
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_2").set(badPayload)
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_3").set(
      validProjectPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Owner can delete
  await assertSucceeds(projRef.delete());
});

test("Cross-user read, list, update, and delete are strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").delete());
});

test("Owner can create logs and manage studio settings, cannot tamper log or use wrong doc id", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1");

  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      level: "ERROR",
      source: "VIDEO_API",
      modelName: "gemini-omni-1.2-flash",
      message: "HTTP 429 quota exceeded",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Logs are append-only
  await assertFails(logRef.update({ message: "Tampered" }));

  // Studio settings must use doc id 'studio'
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("studio").set({
      userId: ALICE_UID,
      providerId: "gemini_omni",
      defaultModel: "gemini-omni-1.2-flash",
      customBaseUrl: "https://generativelanguage.googleapis.com",
      defaultAspectRatio: "16:9",
      defaultResolution: "720p",
      defaultQuality: "High Quality",
      defaultAudioMode: "Native AI Audio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other_doc").set({
      userId: ALICE_UID,
      providerId: "gemini_omni",
      defaultModel: "gemini-omni-1.2-flash",
      customBaseUrl: "",
      defaultAspectRatio: "16:9",
      defaultResolution: "720p",
      defaultQuality: "High Quality",
      defaultAudioMode: "Native AI Audio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
