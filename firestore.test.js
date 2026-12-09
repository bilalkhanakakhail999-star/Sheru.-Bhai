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

test("Unauthenticated user: denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").where("visibility", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("rooms").doc("room_1").set({
      hostId: ALICE_UID,
      name: "Mumbai Sunset",
      visibility: "PUBLIC",
      weather: "SUNSET",
      playerCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profiles: owner CRUD succeeds, cross-user read/write fails, shadow key rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "SheruBhai",
      characterType: "BOY_SHERU",
      outfitColor: "AMBER",
      coins: 500,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      characterType: "GIRL_PRIYA",
      outfitColor: "CYAN",
      coins: 750,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable userId or createdAt update fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      coins: 99999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Extra @DocumentId "id" field fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      characterType: "BOY_ARJUN",
      outfitColor: "GOLD",
      coins: 100,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Multiplayer rooms: public list query aligned, unfiltered list fails, host controls delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("mumbai_1").set({
      hostId: ALICE_UID,
      name: "Marine Drive Free Roam",
      visibility: "PUBLIC",
      weather: "SUNSET",
      playerCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query matches rule
  await assertSucceeds(
    bobDb.collection("rooms").where("visibility", "==", "PUBLIC").get()
  );

  // Unfiltered query fails
  await assertFails(bobDb.collection("rooms").get());

  // Bob can update playerCount/weather in public room
  await assertSucceeds(
    bobDb.collection("rooms").doc("mumbai_1").update({
      playerCount: 2,
      weather: "NIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot rename or delete Alice's room
  await assertFails(
    bobDb.collection("rooms").doc("mumbai_1").update({
      name: "Hijacked Room",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("rooms").doc("mumbai_1").delete());
});

test("Room players & messages: own player state sync, cross-user tamper denied, parent room required", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Orphaned player in nonexistent room fails
  await assertFails(
    aliceDb.collection("rooms").doc("missing_room").collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomVisibility: "PUBLIC",
      displayName: "Sheru",
      characterType: "BOY_SHERU",
      outfitColor: "AMBER",
      x: 0,
      y: 0,
      z: 0,
      yaw: 0,
      speed: 0,
      actionState: "IDLE",
      vehicleType: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("mumbai_1").set({
      hostId: ALICE_UID,
      name: "Goa Coastline",
      visibility: "PUBLIC",
      weather: "DAY",
      playerCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice and Bob join
  await assertSucceeds(
    aliceDb.collection("rooms").doc("mumbai_1").collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomVisibility: "PUBLIC",
      displayName: "Sheru",
      characterType: "BOY_SHERU",
      outfitColor: "AMBER",
      x: 12.5,
      y: 0.0,
      z: -40.0,
      yaw: 90.0,
      speed: 24.5,
      actionState: "DRIVE_CAR",
      vehicleType: "SUPERCAR",
      emoteText: "Chalo beach!",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("mumbai_1").collection("players").doc(BOB_UID).set({
      userId: BOB_UID,
      roomVisibility: "PUBLIC",
      displayName: "Priya",
      characterType: "GIRL_PRIYA",
      outfitColor: "CYAN",
      x: 150.0,
      y: -0.4,
      z: 40.0,
      yaw: 180.0,
      speed: 4.5,
      actionState: "SWIM",
      vehicleType: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered list query succeeds, unfiltered fails
  await assertSucceeds(
    aliceDb.collection("rooms").doc("mumbai_1").collection("players").where("roomVisibility", "==", "PUBLIC").get()
  );
  await assertFails(
    aliceDb.collection("rooms").doc("mumbai_1").collection("players").get()
  );

  // Cross-user player update fails
  await assertFails(
    bobDb.collection("rooms").doc("mumbai_1").collection("players").doc(ALICE_UID).update({
      x: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Out-of-bounds coordinates rejected
  await assertFails(
    aliceDb.collection("rooms").doc("mumbai_1").collection("players").doc(ALICE_UID).update({
      x: 9999.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Messages
  await assertSucceeds(
    aliceDb.collection("rooms").doc("mumbai_1").collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Sheru",
      roomVisibility: "PUBLIC",
      text: "Race at Marine Highway!",
      createdAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("mumbai_1").collection("messages").where("roomVisibility", "==", "PUBLIC").get()
  );
  await assertFails(
    bobDb.collection("rooms").doc("mumbai_1").collection("messages").doc("msg_1").delete()
  );
});
