const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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

test("Unauthenticated users are denied all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("friendCodes").doc("PAW123").get());
  await assertFails(unauthDb.collection("interactions").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      petName: "Mochi",
      petSpecies: "MOCHI",
      petMood: "HAPPY",
      friendCode: "PAW123",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile enforces owner-only access, schema, and immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  // Valid create payload mirroring Kotlin PetRepository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      petName: "Mochi",
      petSpecies: "MOCHI",
      petMood: "HAPPY",
      friendCode: "PAW123",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      petName: "Boba",
      petSpecies: "BOBA",
      petMood: "HAPPY",
      friendCode: "BOB456",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Reject ghost field / @DocumentId 'id'
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      petName: "Boba",
      petSpecies: "BOBA",
      petMood: "HAPPY",
      friendCode: "BOB456",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      petName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      petName: "Luna",
      petSpecies: "GIRL",
      avatarStyle: "WAVY|BROWN|MEDIUM|ROSE|LIGHT",
      petMood: "LOVED",
      lastVisitorName: "Leo",
      lastVisitorSpecies: "BOY",
      lastReactionType: "KISS",
      lastReactionNote: "Sending a big pücük!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable friendCode and createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      friendCode: "NEW999",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Friend codes allow exact lookup, forbid listing, and enforce ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("friendCodes").doc("PAW123").set({
      ownerUid: ALICE_UID,
      petName: "Luna",
      petSpecies: "GIRL",
      ownerLabel: "Alice",
      avatarStyle: "WAVY|BROWN|MEDIUM|ROSE|LIGHT",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Signed-in peer can fetch exact code
  await assertSucceeds(bobDb.collection("friendCodes").doc("PAW123").get());

  // Listing / scraping friend codes is forbidden
  await assertFails(bobDb.collection("friendCodes").get());

  // Peer cannot overwrite Alice's code
  await assertFails(
    bobDb.collection("friendCodes").doc("PAW123").update({
      petName: "Stolen",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid code format rejected
  await assertFails(
    bobDb.collection("friendCodes").doc("bad").set({
      ownerUid: BOB_UID,
      petName: "Boba",
      petSpecies: "BOBA",
      ownerLabel: "Bob",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Friends subcollection is isolated to owner and matches Kotlin list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      friendUid: BOB_UID,
      friendCode: "BOB456",
      petName: "Leo",
      petSpecies: "BOY",
      ownerLabel: "Bob",
      avatarStyle: "MESSY|BROWN|TALL|MUSTARD|LIGHT",
      lastAction: "VISIT",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cannot add self as friend
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(ALICE_UID).set({
      friendUid: ALICE_UID,
      friendCode: "PAW123",
      petName: "Mochi",
      petSpecies: "MOCHI",
      ownerLabel: "Alice",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner list succeeds on empty or populated subcollection
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("friends").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("friends").get());

  // Cross-user read/list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("friends").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).get());
});

test("Interactions enforce participant isolation, valid types, status lock, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const validInteraction = {
    senderUid: ALICE_UID,
    recipientUid: BOB_UID,
    participantUids: [ALICE_UID, BOB_UID],
    senderPetName: "Luna",
    senderPetSpecies: "GIRL",
    senderOwnerLabel: "Alice",
    senderFriendCode: "PAW123",
    senderAvatarStyle: "WAVY|BROWN|MEDIUM|ROSE|LIGHT",
    recipientPetName: "Leo",
    type: "VISIT",
    note: "Knock knock!",
    status: "SENT",
    createdAt: past,
    updatedAt: past,
  };

  await assertSucceeds(aliceDb.collection("interactions").doc("ix_1").set(validInteraction));
  await assertSucceeds(
    aliceDb.collection("interactions").doc("ix_sit").set({
      ...validInteraction,
      type: "SIT",
      note: "Sitting right next to you!",
    })
  );
  await assertSucceeds(
    aliceDb.collection("interactions").doc("ix_gift_mood").set({
      ...validInteraction,
      type: "FLOWER",
      senderMood: "MOTIVATED",
      note: "Good luck today!",
    })
  );
  await assertSucceeds(
    aliceDb.collection("interactions").doc("ix_b2b").set({
      ...validInteraction,
      type: "BACK_TO_BACK",
      senderMood: "SAD",
      note: "Sitting back-to-back...",
    })
  );
  await assertSucceeds(
    aliceDb.collection("interactions").doc("ix_selfie").set({
      ...validInteraction,
      type: "SELFIE",
      senderMood: "EXCITED",
      note: "Say cheese!",
    })
  );
  await assertSucceeds(
    aliceDb.collection("interactions").doc("ix_gn").set({
      ...validInteraction,
      type: "GOOD_NIGHT_KISS",
      senderMood: "LOVED",
      note: "Good night kiss!",
    })
  );
  await assertFails(
    aliceDb.collection("interactions").doc("ix_badmood").set({
      ...validInteraction,
      senderMood: "INVALID_MOOD",
    })
  );

  // Spoofed sender rejected
  await assertFails(
    charlieDb.collection("interactions").doc("ix_spoof").set({
      ...validInteraction,
      senderUid: ALICE_UID,
    })
  );

  // Invalid reaction type rejected
  await assertFails(
    aliceDb.collection("interactions").doc("ix_badtype").set({
      ...validInteraction,
      type: "UNKNOWN",
    })
  );

  // Unfiltered list rejected
  await assertFails(aliceDb.collection("interactions").get());

  // Filtered participant query succeeds for Alice and Bob
  await assertSucceeds(
    aliceDb.collection("interactions").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("interactions").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Third party cannot read or list
  await assertFails(charlieDb.collection("interactions").doc("ix_1").get());
  await assertFails(
    charlieDb.collection("interactions").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Sender cannot mark their own sent interaction as SEEN
  await assertFails(
    aliceDb.collection("interactions").doc("ix_1").update({
      status: "SEEN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Recipient can mark SEEN and then REPLIED
  await assertSucceeds(
    bobDb.collection("interactions").doc("ix_1").update({
      status: "SEEN",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("interactions").doc("ix_1").update({
      status: "REPLIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents edits after REPLIED
  await assertFails(
    bobDb.collection("interactions").doc("ix_1").update({
      status: "SEEN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
