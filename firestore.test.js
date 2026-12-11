const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const pastTimestamp = () => new Date(Date.now() - 1000);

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

// --- DAILY GOALS SECURITY & VALIDATION TESTS ---

test("Unauthenticated user: cannot read or write daily goals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("daily_goals").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("daily_goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Unauthorized goal",
      category: "Productivity",
      isCompleted: false,
      dateString: "2026-11-14",
      priority: "high",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
});

test("Authenticated user: cannot read or write another user's daily goals", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("daily_goals").doc("bob_goal").set({
      userId: BOB_UID,
      title: "Bob confidential goal",
      category: "Work",
      isCompleted: false,
      dateString: "2026-11-14",
      priority: "medium",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("daily_goals").doc("bob_goal").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("daily_goals").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("daily_goals").doc("bob_goal").delete()
  );
});

test("Authenticated owner: can create, read, toggle, and delete own daily goal", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const goalRef = aliceDb.collection("users").doc(ALICE_UID).collection("daily_goals").doc("goal_1");

  await assertSucceeds(
    goalRef.set({
      userId: ALICE_UID,
      title: "Complete Android HUD build",
      category: "Productivity",
      isCompleted: false,
      dateString: "2026-11-14",
      priority: "high",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_goals").get()
  );

  await assertSucceeds(
    goalRef.update({
      isCompleted: true,
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(goalRef.delete());
});

test("Validation rejects daily goal with invalid priority or spoofed userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_goals").doc("bad_priority").set({
      userId: ALICE_UID,
      title: "Bad priority goal",
      category: "Productivity",
      isCompleted: false,
      dateString: "2026-11-14",
      priority: "urgent_invalid",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_goals").doc("spoofed_uid").set({
      userId: BOB_UID,
      title: "Spoofed owner",
      category: "Productivity",
      isCompleted: false,
      dateString: "2026-11-14",
      priority: "medium",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
});

// --- REMINDERS SECURITY & VALIDATION TESTS ---

test("Unauthenticated and cross-user access to reminders is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("reminders").doc("bob_rem").set({
      userId: BOB_UID,
      title: "Team standup",
      notes: "Sync telemetry",
      dueAtMillis: 1800000000000,
      category: "Work",
      isCompleted: false,
      priority: "high",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("reminders").get()
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("reminders").doc("bob_rem").get()
  );
});

test("Authenticated owner: can create, update, query, and delete own reminder", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const remRef = aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1");

  await assertSucceeds(
    remRef.set({
      userId: ALICE_UID,
      title: "Check NIFTY50 close",
      notes: "Review RSI threshold alerts",
      dueAtMillis: 1800000000000,
      category: "Market",
      isCompleted: false,
      priority: "high",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").orderBy("dueAtMillis", "asc").get()
  );

  await assertSucceeds(
    remRef.update({
      isCompleted: true,
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(remRef.delete());
});

// --- VOICE INTERACTION HISTORY SECURITY & VALIDATION TESTS ---

test("Unauthenticated and cross-user access to voice_interactions is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("voice_interactions").doc("bob_log").set({
      userId: BOB_UID,
      commandTranscript: "Call Mom",
      jarvisResponse: "Dialing Mom now.",
      language: "en",
      actionCategory: "contact_call",
      isPinned: false,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("voice_interactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("voice_interactions").doc("v_unauth").set({
      userId: BOB_UID,
      commandTranscript: "Hack",
      jarvisResponse: "No",
      language: "en",
      actionCategory: "chat",
      isPinned: false,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("voice_interactions").doc("bob_log").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("voice_interactions").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("voice_interactions").doc("bob_log").delete()
  );
});

test("Authenticated owner: can create, query, pin/unpin, and delete own voice interactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("voice_interactions").doc("log_1");

  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      commandTranscript: "टॉर्च चालू करो",
      jarvisResponse: "टॉर्च चालू कर दी गई है।",
      language: "hi",
      actionCategory: "device_control",
      isPinned: false,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_interactions").orderBy("createdAt", "desc").get()
  );

  await assertSucceeds(
    logRef.update({
      isPinned: true,
      updatedAt: pastTimestamp(),
    })
  );

  // Transcript content must remain immutable after creation
  await assertFails(
    logRef.update({
      commandTranscript: "Altered transcript",
      updatedAt: pastTimestamp(),
    })
  );

  // Invalid language code rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_interactions").doc("bad_lang").set({
      userId: ALICE_UID,
      commandTranscript: "Hello",
      jarvisResponse: "Hi",
      language: "fr",
      actionCategory: "chat",
      isPinned: false,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(logRef.delete());
});

// --- SMART HOME DEVICES SECURITY & VALIDATION TESTS ---

test("Unauthenticated and cross-user access to smart_devices is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("smart_devices").doc("bob_lock").set({
      userId: BOB_UID,
      name: "Front Door Lock",
      room: "Entryway",
      deviceType: "SMART_LOCK",
      protocol: "MQTT",
      commandTopic: "home/entry/lock/set",
      stateTopic: "home/entry/lock/state",
      payloadFormat: "JSON",
      powerOn: false,
      brightnessPercent: 0,
      targetTempC: 22.0,
      currentTempC: 22.0,
      thermostatMode: "OFF",
      locked: true,
      online: true,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("smart_devices").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("smart_devices").doc("unauth_light").set({
      userId: BOB_UID,
      name: "Rogue Light",
      room: "Living Room",
      deviceType: "LIGHT",
      protocol: "MQTT",
      commandTopic: "home/living/light/set",
      stateTopic: "home/living/light/state",
      payloadFormat: "JSON",
      powerOn: true,
      brightnessPercent: 80,
      targetTempC: 22.0,
      currentTempC: 22.0,
      thermostatMode: "OFF",
      locked: true,
      online: true,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("smart_devices").doc("bob_lock").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("smart_devices").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("smart_devices").doc("bob_lock").update({
      locked: false,
      updatedAt: pastTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("smart_devices").doc("bob_lock").delete()
  );
});

test("Authenticated owner: can create, update state, reject invalid payloads, and delete smart_devices", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const deviceRef = aliceDb.collection("users").doc(ALICE_UID).collection("smart_devices").doc("dev_thermostat");

  await assertSucceeds(
    deviceRef.set({
      userId: ALICE_UID,
      name: "Living Room Thermostat",
      room: "Living Room",
      deviceType: "THERMOSTAT",
      protocol: "MQTT",
      commandTopic: "home/living/thermostat/set",
      stateTopic: "home/living/thermostat/state",
      payloadFormat: "JSON",
      powerOn: true,
      brightnessPercent: 100,
      targetTempC: 22.5,
      currentTempC: 24.0,
      thermostatMode: "COOL",
      locked: true,
      online: true,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("smart_devices").orderBy("createdAt", "desc").get()
  );

  await assertSucceeds(
    deviceRef.update({
      targetTempC: 21.0,
      thermostatMode: "AUTO",
      updatedAt: pastTimestamp(),
    })
  );

  // Reject out-of-range thermostat temperature
  await assertFails(
    deviceRef.update({
      targetTempC: 55.0,
      updatedAt: pastTimestamp(),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    deviceRef.update({
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  // Reject invalid device type
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("smart_devices").doc("bad_type").set({
      userId: ALICE_UID,
      name: "Toaster",
      room: "Kitchen",
      deviceType: "TOASTER",
      protocol: "MQTT",
      commandTopic: "home/kitchen/toaster/set",
      stateTopic: "",
      payloadFormat: "JSON",
      powerOn: false,
      brightnessPercent: 0,
      targetTempC: 22.0,
      currentTempC: 22.0,
      thermostatMode: "OFF",
      locked: true,
      online: true,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  await assertSucceeds(deviceRef.delete());
});

