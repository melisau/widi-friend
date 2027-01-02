const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const { arrayRemove, arrayUnion, deleteField, serverTimestamp } = require("firebase/firestore");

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

  // Every animal of the app is a valid species, anything else is not
  for (const petSpecies of ["MILO", "PANKO", "POMI"]) {
    await assertSucceeds(
      aliceDb.collection("users").doc(ALICE_UID).update({ petSpecies, updatedAt: past })
    );
  }
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ petSpecies: "DRAGON", updatedAt: past })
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

  // Like PetRepository.updateBirthday
  const mine = aliceDb.collection("users").doc(ALICE_UID);
  const now = () => new Date(Date.now() - 500);
  await assertSucceeds(mine.update({ birthday: "03-14", updatedAt: now() }));
  await assertFails(mine.update({ birthday: "1999-03-14", updatedAt: now() }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ birthday: "03-15", updatedAt: now() }));
  await assertSucceeds(mine.update({ petMood: "HAPPY", updatedAt: now() }));
  await assertSucceeds(mine.update({ birthday: deleteField(), updatedAt: now() }));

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

// --- Friendship helpers: the same payloads and batches as Kotlin PetRepository ---
const CODES = { [ALICE_UID]: "PAW123", [BOB_UID]: "BOB456", [CHARLIE_UID]: "CHA789" };
const dbOf = (uid) => testEnv.authenticatedContext(uid).firestore();
const friendDoc = (db, owner, friend) => db.collection("users").doc(owner).collection("friends").doc(friend);
const requestDoc = (db, to, from) => db.collection("users").doc(to).collection("friendRequests").doc(from);
const blockDoc = (db, owner, blocked) => db.collection("users").doc(owner).collection("blocks").doc(blocked);

function card(uid, past = new Date(Date.now() - 5000)) {
  return {
    friendCode: CODES[uid],
    petName: "Leo",
    petSpecies: "BOY",
    ownerLabel: "Owner",
    avatarStyle: "MESSY|BROWN|TALL|MUSTARD|LIGHT",
    createdAt: past,
    updatedAt: past,
  };
}
const link = (friendUid) => ({ friendUid, lastAction: "GREETING", ...card(friendUid) });
const friendRequest = (fromUid) => ({ fromUid, ...card(fromUid) });
function block(blockedUid) {
  const { friendCode, updatedAt, ...rest } = card(blockedUid);
  return { blockedUid, ...rest };
}
function visit(from, to) {
  const past = new Date(Date.now() - 5000);
  return {
    senderUid: from,
    recipientUid: to,
    participantUids: [from, to],
    senderPetName: "Luna",
    senderPetSpecies: "GIRL",
    senderOwnerLabel: "Owner",
    senderFriendCode: CODES[from],
    recipientPetName: "Leo",
    type: "VISIT",
    note: "Knock knock!",
    status: "SENT",
    createdAt: past,
    updatedAt: past,
  };
}
const sendVisit = (from, to) => dbOf(from).collection("interactions").doc().set(visit(from, to));

function accept(me, from) {
  const db = dbOf(me);
  const batch = db.batch();
  batch.set(friendDoc(db, me, from), link(from));
  batch.set(friendDoc(db, from, me), link(me));
  batch.delete(requestDoc(db, me, from));
  batch.delete(requestDoc(db, from, me));
  return batch.commit();
}

function blockUser(me, other) {
  const db = dbOf(me);
  const batch = db.batch();
  batch.set(blockDoc(db, me, other), block(other));
  batch.delete(friendDoc(db, me, other));
  batch.delete(friendDoc(db, other, me));
  batch.delete(requestDoc(db, me, other));
  batch.delete(requestDoc(db, other, me));
  return batch.commit();
}

/** Records as older versions left them, written past the rules. */
const seed = (write) => testEnv.withSecurityRulesDisabled((context) => write(context.firestore()));
const seedFriends = (a, b) =>
  seed(async (db) => {
    await friendDoc(db, a, b).set(link(b));
    await friendDoc(db, b, a).set(link(a));
  });

test("Friends list is private, only the friend may check the record about themselves", async () => {
  await seedFriends(ALICE_UID, BOB_UID);

  await assertSucceeds(dbOf(ALICE_UID).collection("users").doc(ALICE_UID).collection("friends").get());
  await assertSucceeds(dbOf(CHARLIE_UID).collection("users").doc(CHARLIE_UID).collection("friends").get());
  await assertFails(dbOf(BOB_UID).collection("users").doc(ALICE_UID).collection("friends").get());
  await assertSucceeds(friendDoc(dbOf(BOB_UID), ALICE_UID, BOB_UID).get());
  await assertFails(friendDoc(dbOf(CHARLIE_UID), ALICE_UID, BOB_UID).get());

  // Owner may refresh the card, not the identity
  const mine = friendDoc(dbOf(ALICE_UID), ALICE_UID, BOB_UID);
  await assertSucceeds(mine.update({ petName: "Leon", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(mine.update({ friendCode: "NEW999", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(
    friendDoc(dbOf(BOB_UID), ALICE_UID, BOB_UID).update({ petName: "Hacked", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Nobody can create a friend record without a request", async () => {
  await assertFails(friendDoc(dbOf(ALICE_UID), ALICE_UID, BOB_UID).set(link(BOB_UID)));
  await assertFails(friendDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).set(link(ALICE_UID)));
  await assertFails(friendDoc(dbOf(ALICE_UID), ALICE_UID, ALICE_UID).set(link(ALICE_UID)));

  // Both records at once do not help either, nor does the sender accepting their own request
  await assertFails(accept(ALICE_UID, BOB_UID));
  await assertSucceeds(requestDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).set(friendRequest(ALICE_UID)));
  await assertFails(accept(ALICE_UID, BOB_UID));
});

test("Friend requests are sent in one's own name and seen by the two sides only", async () => {
  const sent = requestDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID);
  await assertSucceeds(sent.set(friendRequest(ALICE_UID)));
  await assertSucceeds(sent.set(friendRequest(ALICE_UID))); // sending it again is harmless

  await assertFails(requestDoc(dbOf(CHARLIE_UID), BOB_UID, ALICE_UID).set(friendRequest(ALICE_UID)));
  await assertFails(requestDoc(dbOf(CHARLIE_UID), BOB_UID, CHARLIE_UID).set(friendRequest(ALICE_UID)));
  await assertFails(requestDoc(dbOf(ALICE_UID), ALICE_UID, ALICE_UID).set(friendRequest(ALICE_UID)));
  await assertFails(sent.set({ ...friendRequest(ALICE_UID), extra: true }));

  await assertSucceeds(dbOf(BOB_UID).collection("users").doc(BOB_UID).collection("friendRequests").get());
  await assertFails(dbOf(ALICE_UID).collection("users").doc(BOB_UID).collection("friendRequests").get());
  await assertSucceeds(sent.get());
  await assertFails(requestDoc(dbOf(CHARLIE_UID), BOB_UID, ALICE_UID).get());

  // A third party cannot remove it, the recipient can decline it
  await assertFails(requestDoc(dbOf(CHARLIE_UID), BOB_UID, ALICE_UID).delete());
  await assertSucceeds(requestDoc(dbOf(BOB_UID), BOB_UID, ALICE_UID).delete());
  await assertFails(accept(BOB_UID, ALICE_UID));
});

test("Accepting creates both records at once and uses the request up", async () => {
  await assertSucceeds(requestDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).set(friendRequest(ALICE_UID)));
  const db = dbOf(BOB_UID);

  // Only one of the two records, or a request that stays, is refused
  const half = db.batch();
  half.set(friendDoc(db, BOB_UID, ALICE_UID), link(ALICE_UID));
  half.delete(requestDoc(db, BOB_UID, ALICE_UID));
  await assertFails(half.commit());
  const kept = db.batch();
  kept.set(friendDoc(db, BOB_UID, ALICE_UID), link(ALICE_UID));
  kept.set(friendDoc(db, ALICE_UID, BOB_UID), link(BOB_UID));
  await assertFails(kept.commit());

  await assertSucceeds(accept(BOB_UID, ALICE_UID));
  await assertSucceeds(sendVisit(ALICE_UID, BOB_UID));
  await assertSucceeds(sendVisit(BOB_UID, ALICE_UID));
});

test("Removing a friend works for both sides and stops visits", async () => {
  await seedFriends(ALICE_UID, BOB_UID);
  await assertFails(friendDoc(dbOf(CHARLIE_UID), ALICE_UID, BOB_UID).delete());

  const db = dbOf(ALICE_UID);
  const batch = db.batch();
  batch.delete(friendDoc(db, ALICE_UID, BOB_UID));
  batch.delete(friendDoc(db, BOB_UID, ALICE_UID));
  batch.delete(requestDoc(db, BOB_UID, ALICE_UID));
  await assertSucceeds(batch.commit());

  await assertFails(sendVisit(ALICE_UID, BOB_UID));
  await assertFails(sendVisit(BOB_UID, ALICE_UID));
  await assertFails(accept(BOB_UID, ALICE_UID));
});

test("A blocked person can send neither requests nor visits, until unblocked", async () => {
  await seedFriends(ALICE_UID, BOB_UID);
  await assertSucceeds(sendVisit(BOB_UID, ALICE_UID));
  await assertSucceeds(blockUser(ALICE_UID, BOB_UID));

  await assertFails(sendVisit(BOB_UID, ALICE_UID));
  await assertFails(sendVisit(ALICE_UID, BOB_UID));
  await assertFails(requestDoc(dbOf(BOB_UID), ALICE_UID, BOB_UID).set(friendRequest(BOB_UID)));
  await assertFails(requestDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).set(friendRequest(ALICE_UID)));

  // Bob cannot see or lift the block
  await assertFails(blockDoc(dbOf(BOB_UID), ALICE_UID, BOB_UID).get());
  await assertFails(blockDoc(dbOf(BOB_UID), ALICE_UID, BOB_UID).delete());
  await assertFails(blockDoc(dbOf(BOB_UID), ALICE_UID, CHARLIE_UID).set(block(CHARLIE_UID)));

  // The block counts even where friend records and a request are left over
  await seedFriends(ALICE_UID, BOB_UID);
  await assertFails(sendVisit(BOB_UID, ALICE_UID));
  await seed((db) => requestDoc(db, ALICE_UID, BOB_UID).set(friendRequest(BOB_UID)));
  await assertFails(accept(ALICE_UID, BOB_UID));

  await assertSucceeds(dbOf(ALICE_UID).collection("users").doc(ALICE_UID).collection("blocks").get());
  await assertSucceeds(blockDoc(dbOf(ALICE_UID), ALICE_UID, BOB_UID).delete());
  await assertSucceeds(requestDoc(dbOf(BOB_UID), ALICE_UID, BOB_UID).set(friendRequest(BOB_UID)));
});

test("Old one-sided records stay and become mutual with a request or by adding back", async () => {
  await seed(async (db) => {
    await friendDoc(db, ALICE_UID, BOB_UID).set(link(BOB_UID));
    await friendDoc(db, ALICE_UID, CHARLIE_UID).set(link(CHARLIE_UID));
  });
  await assertSucceeds(friendDoc(dbOf(ALICE_UID), ALICE_UID, BOB_UID).get());
  await assertFails(sendVisit(ALICE_UID, BOB_UID));
  await assertFails(sendVisit(BOB_UID, ALICE_UID));

  // Alice asks, Bob accepts over the record she already has
  await assertSucceeds(friendDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).get()); // missing: not mutual
  await assertSucceeds(requestDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).set(friendRequest(ALICE_UID)));
  await assertSucceeds(accept(BOB_UID, ALICE_UID));
  await assertSucceeds(sendVisit(ALICE_UID, BOB_UID));

  // Charlie adds Alice back on their own
  await assertSucceeds(friendDoc(dbOf(CHARLIE_UID), CHARLIE_UID, ALICE_UID).set(link(ALICE_UID)));
  await assertSucceeds(sendVisit(CHARLIE_UID, ALICE_UID));
});

test("Strangers and one-sided friends cannot send visits", async () => {
  await assertFails(sendVisit(ALICE_UID, BOB_UID));
  await seedFriends(ALICE_UID, BOB_UID);
  await assertFails(sendVisit(CHARLIE_UID, ALICE_UID));
  await assertFails(sendVisit(ALICE_UID, CHARLIE_UID));
});

// The same fields as Kotlin OwnHome.asDocument
const home = (changes = {}) => ({
  petName: "Leo",
  petSpecies: "BOY",
  avatarStyle: "PONYTAIL|DARK_BROWN|MEDIUM|CHARCOAL|MEDIUM|2|B|GR|R|GO|N|CTUSUA|NPFNNGBRD",
  mood: "WORKING",
  weatherEffect: "RAIN",
  updatedAt: new Date(Date.now() - 1000),
  ...changes,
});
const homeDoc = (reader, owner) => dbOf(reader).collection("homes").doc(owner);

test("A home may tell the clock of its owner in whole minutes from UTC", async () => {
  for (const utcOffset of [0, 180, 345, -210, -720, 840]) {
    await assertSucceeds(homeDoc(BOB_UID, BOB_UID).set(home({ utcOffset })));
  }
  await assertSucceeds(homeDoc(BOB_UID, BOB_UID).set(home()));
  for (const utcOffset of [-721, 841, 180.5, "180", "Europe/Istanbul", null]) {
    await assertFails(homeDoc(BOB_UID, BOB_UID).set(home({ utcOffset })));
  }
});

test("A home is read by approved friends only, and nobody can list homes", async () => {
  await assertSucceeds(homeDoc(BOB_UID, BOB_UID).set(home()));
  await assertSucceeds(homeDoc(BOB_UID, BOB_UID).get());
  await assertFails(homeDoc(ALICE_UID, BOB_UID).get());
  await assertFails(testEnv.unauthenticatedContext().firestore().collection("homes").doc(BOB_UID).get());

  // A request or a one-sided record is not enough, whichever side has it
  await assertSucceeds(requestDoc(dbOf(ALICE_UID), BOB_UID, ALICE_UID).set(friendRequest(ALICE_UID)));
  await assertFails(homeDoc(ALICE_UID, BOB_UID).get());
  await seed((db) => friendDoc(db, ALICE_UID, BOB_UID).set(link(BOB_UID)));
  await assertFails(homeDoc(ALICE_UID, BOB_UID).get());

  await assertSucceeds(accept(BOB_UID, ALICE_UID));
  await assertSucceeds(homeDoc(ALICE_UID, BOB_UID).get());
  await assertSucceeds(homeDoc(BOB_UID, ALICE_UID).get()); // shares nothing yet, which is no error
  await assertFails(homeDoc(CHARLIE_UID, BOB_UID).get());
  await assertFails(dbOf(ALICE_UID).collection("homes").get());

  // The profile itself stays closed to friends
  await assertFails(dbOf(ALICE_UID).collection("users").doc(BOB_UID).get());

  // Over with the friendship, and with a block even where records are left over
  await assertSucceeds(blockUser(BOB_UID, ALICE_UID));
  await assertFails(homeDoc(ALICE_UID, BOB_UID).get());
  await seedFriends(ALICE_UID, BOB_UID);
  await assertFails(homeDoc(ALICE_UID, BOB_UID).get());
});

test("A home is written by its owner only and holds nothing but the allowed fields", async () => {
  await seedFriends(ALICE_UID, BOB_UID);
  await assertSucceeds(homeDoc(BOB_UID, BOB_UID).set(home()));
  await assertSucceeds(homeDoc(BOB_UID, BOB_UID).set(home({ mood: "SLEEPY", weatherEffect: "MOON" })));
  await assertFails(homeDoc(ALICE_UID, BOB_UID).set(home()));
  await assertFails(homeDoc(ALICE_UID, BOB_UID).delete());

  const mine = homeDoc(BOB_UID, BOB_UID);
  await assertFails(mine.set(home({ latitude: 41.0, longitude: 29.0 })));
  await assertFails(mine.set(home({ place: "Istanbul" })));
  await assertFails(mine.update({ friendCode: "BOB456" }));
  await assertFails(mine.set(home({ mood: "HUNGRY" })));
  await assertFails(mine.set(home({ weatherEffect: "41.0,29.0" })));
  await assertFails(mine.set(home({ petSpecies: "CAT" })));
  await assertFails(mine.set(home({ petName: "" })));
  await assertFails(mine.set(home({ updatedAt: new Date(Date.now() + 60000) })));
  const { mood, ...withoutMood } = home();
  await assertFails(mine.set(withoutMood));

  // The birthday is optional and has no year
  await assertSucceeds(mine.set(home({ birthday: "02-29" })));
  for (const birthday of ["1999-02-28", "13-01", "00-10", "04-32", "4-3", "", 42, null]) {
    await assertFails(mine.set(home({ birthday })));
  }

  await assertSucceeds(mine.delete());
});

test("The days of two friends are seen and changed by these two only, and go with the friendship", async () => {
  const past = new Date(Date.now() - 5000);
  const days = `sharedDays/${ALICE_UID}/with/${BOB_UID}`;
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const reunion = { reunion: "2027-01-14", updatedAt: serverTimestamp() };

  // Strangers, and a friendship of one side only
  await assertFails(aliceDb.doc(days).set(reunion, { merge: true }));
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(`users/${ALICE_UID}/friends/${BOB_UID}`).set({ friendUid: BOB_UID });
  });
  await assertFails(aliceDb.doc(days).set(reunion, { merge: true }));
  await assertFails(aliceDb.doc(days).get());
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(`users/${BOB_UID}/friends/${ALICE_UID}`).set({ friendUid: ALICE_UID });
  });

  // Like PetRepository.setSharedDay: each may set, see, change and remove
  await assertSucceeds(aliceDb.doc(days).get());
  await assertSucceeds(aliceDb.doc(days).set(reunion, { merge: true }));
  assert.equal((await assertSucceeds(bobDb.doc(days).get())).data().reunion, "2027-01-14");
  await assertSucceeds(bobDb.doc(days).set({ anniversary: "1998-06-05", updatedAt: serverTimestamp() }, { merge: true }));
  await assertSucceeds(bobDb.doc(days).set({ reunion: deleteField(), updatedAt: serverTimestamp() }, { merge: true }));
  assert.deepEqual(Object.keys((await aliceDb.doc(days).get()).data()).sort(), ["anniversary", "updatedAt"]);

  // Nothing but days, in one place only
  for (const wrong of [{ reunion: "soon" }, { reunion: "2027-13-01" }, { reunion: 5 }, { note: "x" }]) {
    await assertFails(aliceDb.doc(days).set({ ...wrong, updatedAt: past }, { merge: true }));
  }
  await assertFails(aliceDb.doc(`sharedDays/${BOB_UID}/with/${ALICE_UID}`).set(reunion));
  await assertFails(aliceDb.collection(`sharedDays/${ALICE_UID}/with`).get());

  // Nobody else
  await assertFails(charlieDb.doc(days).get());
  await assertFails(charlieDb.doc(days).set(reunion, { merge: true }));
  await assertFails(charlieDb.doc(days).delete());
  await assertFails(testEnv.unauthenticatedContext().firestore().doc(days).get());

  // Blocked or not friends any more: nothing to see, but it can still be deleted
  await assertSucceeds(bobDb.doc(`users/${BOB_UID}/friends/${ALICE_UID}`).delete());
  await assertFails(aliceDb.doc(days).get());
  await assertFails(aliceDb.doc(days).set(reunion, { merge: true }));
  await assertSucceeds(aliceDb.doc(days).delete());
  await assertSucceeds(bobDb.doc(days).delete());
});

test("A visitor is answered from the widget once, also when the phone tries again", async () => {
  await seedFriends(ALICE_UID, BOB_UID);
  const alice = dbOf(ALICE_UID).collection("interactions");
  const bob = dbOf(BOB_UID).collection("interactions");
  await assertSucceeds(alice.doc("visit_1").set(visit(ALICE_UID, BOB_UID)));

  // Like PetRepository.sendVisitReply: a transaction that only writes, with an id chosen on the phone
  const answer = (from, to, id, type) => {
    const db = dbOf(from);
    return db.runTransaction(async (t) => {
      t.set(db.collection("interactions").doc(id), { ...visit(from, to), type });
    });
  };
  const id = "0b54a7de-6f0c-4c0e-9d57-3f1a2b4c5d6e";
  await assertFails(bob.doc(id).get()); // not there yet
  await assertSucceeds(answer(BOB_UID, ALICE_UID, id, "KISS"));
  await assertFails(answer(BOB_UID, ALICE_UID, id, "KISS"));
  await assertSucceeds(bob.doc(id).get()); // so the phone knows that the first try arrived
  const received = await alice.where("participantUids", "array-contains", ALICE_UID).where("recipientUid", "==", ALICE_UID).get();
  assert.equal(received.size, 1);

  // The four buttons
  for (const type of ["GREETING", "VISIT", "ANGRY"]) await assertSucceeds(answer(BOB_UID, ALICE_UID, `answer_${type}`, type));

  // Only the one who was visited can mark the visit as answered
  const replied = { status: "REPLIED", updatedAt: new Date(Date.now() - 1000) };
  await assertFails(alice.doc("visit_1").update(replied));
  await assertSucceeds(bob.doc("visit_1").update(replied));
  await assertFails(bob.doc("visit_1").update(replied));

  // An answer that waited for the internet comes too late after a block, and never from strangers
  await blockUser(ALICE_UID, BOB_UID);
  await assertFails(answer(BOB_UID, ALICE_UID, "too_late", "KISS"));
  await assertFails(bob.doc("too_late").get());
  await assertFails(answer(CHARLIE_UID, ALICE_UID, "stranger", "KISS"));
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
    senderAvatarStyle: "PONYTAIL|DARK_BROWN|MEDIUM|CHARCOAL|MEDIUM|2|B|GR|R|GO|N|CTUSUA|NPFNNGBRD",
    recipientPetName: "Leo",
    type: "VISIT",
    note: "Knock knock!",
    status: "SENT",
    createdAt: past,
    updatedAt: past,
  };

  await seedFriends(ALICE_UID, BOB_UID);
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

test("Deleting an account removes everything about it, in the order of PetRepository.deleteAllData", async () => {
  const past = new Date(Date.now() - 5000);
  const link = (uid) => ({ friendUid: uid, friendCode: "AAA111", petName: "P", petSpecies: "GIRL", ownerLabel: "O", createdAt: past, updatedAt: past });
  const visit = (from, to) => ({ senderUid: from, recipientUid: to, participantUids: [from, to], type: "HUG", note: "", status: "SEEN" });
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`users/${ALICE_UID}`).set({ userId: ALICE_UID });
    await db.doc(`users/${BOB_UID}`).set({ userId: BOB_UID });
    await db.doc("friendCodes/PAW123").set({ ownerUid: ALICE_UID });
    await db.doc(`homes/${ALICE_UID}`).set({ petName: "Mochi" });
    await db.doc(`users/${ALICE_UID}/friends/${BOB_UID}`).set(link(BOB_UID));
    await db.doc(`users/${BOB_UID}/friends/${ALICE_UID}`).set(link(ALICE_UID));
    await db.doc(`sharedDays/${ALICE_UID}/with/${BOB_UID}`).set({ reunion: "2027-01-14", updatedAt: past });
    await db.doc(`users/${ALICE_UID}/friendRequests/${CHARLIE_UID}`).set({ fromUid: CHARLIE_UID });
    await db.doc(`users/${CHARLIE_UID}/friendRequests/${ALICE_UID}`).set({ fromUid: ALICE_UID });
    await db.doc(`users/${ALICE_UID}/blocks/x`).set({ blockedUid: "x" });
    await db.doc(`users/${ALICE_UID}/devices/phone1`).set({ updatedAt: past });
    await db.doc("interactions/sent").set(visit(ALICE_UID, BOB_UID));
    await db.doc("interactions/received").set(visit(BOB_UID, ALICE_UID));
    await db.doc("interactions/others").set(visit(BOB_UID, CHARLIE_UID));
  });

  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const remove = async (refs) => {
    const batch = db.batch();
    refs.forEach((ref) => batch.delete(ref));
    await assertSucceeds(batch.commit());
  };
  const own = async (name) => (await assertSucceeds(db.collection(`users/${ALICE_UID}/${name}`).get())).docs.map((d) => d.ref);

  // Twice: a try that was cut short is repeated
  for (let round = 0; round < 2; round++) {
    await remove([db.doc(`sharedDays/${ALICE_UID}/with/${BOB_UID}`)]);
    await remove([
      db.doc(`homes/${ALICE_UID}`),
      ...(await own("friends")), ...(await own("friendRequests")), ...(await own("blocks")),
      db.doc(`users/${BOB_UID}/friends/${ALICE_UID}`),
      db.doc(`users/${BOB_UID}/friendRequests/${ALICE_UID}`),
      db.doc(`users/${CHARLIE_UID}/friendRequests/${ALICE_UID}`),
    ]);
    const visits = await assertSucceeds(db.collection("interactions").where("participantUids", "array-contains", ALICE_UID).get());
    await remove(visits.docs.map((d) => d.ref));
    const code = await assertSucceeds(db.doc("friendCodes/PAW123").get());
    await remove([...(await own("devices")), ...(code.exists ? [code.ref] : []), db.doc(`users/${ALICE_UID}`)]);
  }

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const all = context.firestore();
    const left = [];
    for (const name of ["users", "homes", "friendCodes", "interactions"]) {
      (await all.collection(name).get()).forEach((d) => left.push(d.ref.path));
    }
    for (const name of ["friends", "friendRequests", "blocks", "devices", "with"]) {
      (await all.collectionGroup(name).get()).forEach((d) => left.push(d.ref.path));
    }
    assert.deepEqual(left.sort(), ["interactions/others", `users/${BOB_UID}`]);
  });
});

test("Only the owner saves, sees and removes their phones, with nothing but the time", async () => {
  const phone = (uid) => testEnv.authenticatedContext(uid).firestore().doc(`users/${ALICE_UID}/devices/fA1_b-2`);
  const now = () => new Date(Date.now() - 1000);
  await assertFails(phone(BOB_UID).set({ updatedAt: now() }));
  await assertFails(phone(ALICE_UID).set({}));
  await assertFails(phone(ALICE_UID).set({ updatedAt: now(), note: "x" }));
  await assertFails(phone(ALICE_UID).set({ updatedAt: new Date(Date.now() + 60000) }));
  await assertSucceeds(phone(ALICE_UID).set({ updatedAt: now() }));
  await assertSucceeds(phone(ALICE_UID).set({ updatedAt: now() }));
  await assertFails(phone(BOB_UID).get());
  await assertFails(phone(BOB_UID).parent.get());
  await assertFails(phone(BOB_UID).delete());
  await assertFails(testEnv.unauthenticatedContext().firestore().doc(`users/${ALICE_UID}/devices/fA1_b-2`).get());
  await assertSucceeds(phone(ALICE_UID).delete());
});

// --- Family groups, written as PetRepository's family part (data/FamilyRepository.kt) writes them ---
const DAVE_UID = "dave_uid_000";
const FAMILY = "AHMET234";
const look = (uid) => ({ friendCode: "AAA111", petName: `Pet ${uid}`.slice(0, 24), petSpecies: "GIRL", ownerLabel: uid.slice(0, 40), avatarStyle: "a|b" });
const as = (uid) => testEnv.authenticatedContext(uid).firestore();
const time = serverTimestamp;
const cardRef = (db, uid) => db.doc(`familyMembers/${FAMILY}_${uid}`);
const askRef = (db, uid) => db.doc(`families/${FAMILY}/joinRequests/${uid}`);
const familyCard = (uid) => ({ familyCode: FAMILY, uid, ...look(uid), createdAt: time(), updatedAt: time() });

function createFamily(uid = ALICE_UID) {
  const db = as(uid);
  return db.batch()
    .set(db.doc(`families/${FAMILY}`), { name: "Aile", ownerUid: uid, memberUids: [uid], createdAt: time(), updatedAt: time() })
    .set(cardRef(db, uid), familyCard(uid))
    .commit();
}
const ask = (uid) => askRef(as(uid), uid).set({ fromUid: uid, ...look(uid), createdAt: time(), updatedAt: time() });
function letIn(byUid, uid, changes = {}) {
  const db = as(byUid);
  return db.batch()
    .update(db.doc(`families/${FAMILY}`), { memberUids: arrayUnion(uid), updatedAt: time() })
    .set(cardRef(db, uid), { ...familyCard(uid), ...changes })
    .delete(askRef(db, uid))
    .commit();
}
function letOut(byUid, uid, changes = {}) {
  const db = as(byUid);
  return db.batch()
    .update(db.doc(`families/${FAMILY}`), { memberUids: arrayRemove(uid), updatedAt: time(), ...changes })
    .delete(cardRef(db, uid))
    .commit();
}
function sayOk(uid) {
  const db = as(uid);
  return db.batch()
    .update(cardRef(db, uid), { okAt: time(), updatedAt: time() })
    .update(db.doc(`families/${FAMILY}`), { signAt: time() })
    .commit();
}
const shutOut = (uid, other) => as(uid).doc(`users/${uid}/blocks/${other}`).set({ blockedUid: other, petName: "P", petSpecies: "GIRL", ownerLabel: "O", createdAt: time() });
async function familyOf(...uids) {
  await assertSucceeds(createFamily(uids[0]));
  for (const uid of uids.slice(1)) {
    await assertSucceeds(ask(uid));
    await assertSucceeds(letIn(uids[0], uid));
  }
}

test("A family code only lets somebody ask; any member lets them in, with the look they sent", async () => {
  await assertSucceeds(createFamily());
  const bob = as(BOB_UID);
  await assertFails(createFamily(BOB_UID)); // not over the one that is there
  await assertFails(bob.doc(`families/${FAMILY}`).get());
  await assertFails(cardRef(bob, ALICE_UID).get());
  await assertFails(bob.collection("families").get());
  await assertFails(bob.collection("familyMembers").get());
  await assertFails(letIn(BOB_UID, BOB_UID));
  await assertFails(bob.doc(`families/${FAMILY}`).update({ memberUids: [ALICE_UID, BOB_UID], updatedAt: time() }));
  await assertFails(letIn(ALICE_UID, BOB_UID)); // who did not ask is not dragged in
  await assertSucceeds(askRef(bob, BOB_UID).get());

  await assertSucceeds(ask(BOB_UID));
  await assertFails(letIn(BOB_UID, BOB_UID));
  await assertFails(askRef(as(CHARLIE_UID), BOB_UID).get());
  await assertFails(askRef(bob, BOB_UID).parent.get());
  await assertSucceeds(askRef(as(ALICE_UID), BOB_UID).parent.get());
  await assertFails(letIn(ALICE_UID, BOB_UID, { ownerLabel: "Somebody else" }));
  await assertSucceeds(letIn(ALICE_UID, BOB_UID));

  // Now Bob is in, sees the others and may let in the next one
  await assertSucceeds(bob.collection("families").where("memberUids", "array-contains", BOB_UID).get());
  await assertSucceeds(cardRef(bob, ALICE_UID).get());
  await assertFails(ask(BOB_UID));
  await assertSucceeds(ask(CHARLIE_UID));
  await assertSucceeds(letIn(BOB_UID, CHARLIE_UID));
  await assertSucceeds(cardRef(as(CHARLIE_UID), ALICE_UID).get());

  await assertSucceeds(ask(DAVE_UID));
  await assertSucceeds(askRef(as(CHARLIE_UID), DAVE_UID).delete()); // declined
  await assertFails(letIn(ALICE_UID, DAVE_UID));
  const unknown = bob.doc(`families/NOBODY22/joinRequests/${BOB_UID}`);
  await assertFails(unknown.set({ fromUid: BOB_UID, ...look(BOB_UID), createdAt: time(), updatedAt: time() }));
});

test("The family opens nobody's own home and no visits", async () => {
  await familyOf(ALICE_UID, BOB_UID);
  await testEnv.withSecurityRulesDisabled((context) => context.firestore().doc(`homes/${ALICE_UID}`).set({ mood: "SAD" }));
  await assertFails(as(BOB_UID).doc(`homes/${ALICE_UID}`).get());
  await assertFails(as(BOB_UID).doc(`users/${ALICE_UID}`).get());
  await assertFails(as(BOB_UID).doc("interactions/v").set({
    senderUid: BOB_UID, recipientUid: ALICE_UID, participantUids: [BOB_UID, ALICE_UID], senderPetName: "B", senderPetSpecies: "GIRL",
    senderOwnerLabel: "Bob", senderFriendCode: "AAA111", recipientPetName: "A", type: "HUG", note: "", status: "SENT", createdAt: time(), updatedAt: time(),
  }));
});

test("Blocking hides two members of a family from each other, and nobody lets in who they have a block with", async () => {
  await familyOf(ALICE_UID, BOB_UID, CHARLIE_UID);
  await assertSucceeds(shutOut(ALICE_UID, BOB_UID));
  await assertFails(cardRef(as(BOB_UID), ALICE_UID).get());
  await assertFails(cardRef(as(ALICE_UID), BOB_UID).get());
  await assertSucceeds(cardRef(as(CHARLIE_UID), ALICE_UID).get());
  await assertSucceeds(cardRef(as(CHARLIE_UID), BOB_UID).get());

  await assertSucceeds(ask(DAVE_UID));
  await assertSucceeds(shutOut(DAVE_UID, CHARLIE_UID));
  await assertFails(letIn(CHARLIE_UID, DAVE_UID));
  await assertSucceeds(letIn(ALICE_UID, DAVE_UID));
  await assertFails(cardRef(as(DAVE_UID), CHARLIE_UID).get());
});

test("I'm fine is said for oneself only, with the time of the server and not in quick succession", async () => {
  await familyOf(ALICE_UID, BOB_UID);
  await assertSucceeds(sayOk(ALICE_UID));
  await assertFails(sayOk(ALICE_UID)); // a second tap within the minute
  const old = new Date(Date.now() - 120_000);
  await testEnv.withSecurityRulesDisabled((context) => cardRef(context.firestore(), ALICE_UID).update({ okAt: old }));
  await assertSucceeds(cardRef(as(ALICE_UID), ALICE_UID).update({ petName: "Neu", updatedAt: time() }));
  await assertSucceeds(sayOk(ALICE_UID));
  await assertFails(cardRef(as(BOB_UID), ALICE_UID).update({ okAt: time(), updatedAt: time() }));
  await assertFails(cardRef(as(BOB_UID), BOB_UID).update({ okAt: old, updatedAt: time() }));
  await assertFails(cardRef(as(BOB_UID), BOB_UID).update({ uid: ALICE_UID }));
  await assertFails(sayOk(CHARLIE_UID));
  await assertFails(as(BOB_UID).doc(`families/${FAMILY}`).update({ name: "Other" }));
});

test("Members leave, the owner removes others and hands the group over, the last one deletes it", async () => {
  await familyOf(ALICE_UID, BOB_UID, CHARLIE_UID, DAVE_UID);
  await assertFails(letOut(BOB_UID, CHARLIE_UID));
  await assertFails(cardRef(as(ALICE_UID), BOB_UID).delete()); // not the card alone
  await assertSucceeds(letOut(ALICE_UID, DAVE_UID));
  await assertFails(cardRef(as(DAVE_UID), ALICE_UID).get());
  await assertFails(sayOk(DAVE_UID));
  await assertFails(letOut(BOB_UID, BOB_UID, { ownerUid: CHARLIE_UID }));
  await assertFails(letOut(ALICE_UID, ALICE_UID)); // without an owner
  await assertSucceeds(letOut(ALICE_UID, ALICE_UID, { ownerUid: BOB_UID }));
  await assertSucceeds(letOut(CHARLIE_UID, CHARLIE_UID));
  await assertFails(as(CHARLIE_UID).doc(`families/${FAMILY}`).delete());

  await assertSucceeds(ask(DAVE_UID));
  const bob = as(BOB_UID);
  await assertSucceeds(
    bob.batch().delete(askRef(bob, DAVE_UID)).delete(cardRef(bob, BOB_UID)).delete(bob.doc(`families/${FAMILY}`)).commit()
  );
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const query of [db.collection("families"), db.collection("familyMembers"), db.collectionGroup("joinRequests")]) {
      assert.deepEqual((await query.get()).docs.map((d) => d.ref.path), []);
    }
  });
});
