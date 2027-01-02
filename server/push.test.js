const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { dataOf, requestDataOf, tellPhones, tellFamily } = require("./push");

const visit = {
  senderUid: "mia", recipientUid: "me", participantUids: ["mia", "me"], senderPetName: "Pip", senderPetSpecies: "PIP",
  senderOwnerLabel: "Mia", senderFriendCode: "PAW123", senderAvatarStyle: "a|b", recipientPetName: "Rex",
  type: "HUG", note: "Hi", status: "SENT", createdAt: { seconds: 1800000000, nanoseconds: 999900000 },
};

function fakeDb(ids) {
  const deleted = [];
  const query = {
    orderBy: () => query,
    limit: () => query,
    get: async () => ({
      empty: ids.length === 0,
      docs: ids.map((id) => ({ id, ref: { delete: async () => deleted.push(id) } })),
    }),
  };
  const asked = [];
  return { deleted, asked, collection: (name) => (asked.push(name), query) };
}

function fakeMessaging(errors) {
  const sent = [];
  return {
    sent,
    sendEachForMulticast: async (message) => {
      sent.push(message);
      const responses = message.fids.map((id) => (errors[id] ? { success: false, error: { code: errors[id] } } : { success: true }));
      return { responses, successCount: responses.filter((r) => r.success).length };
    },
  };
}

test("the message holds what the phone shows, only as texts, and nothing else", () => {
  assert.deepEqual(dataOf("v1", visit), {
    kind: "visit", id: "v1", createdAt: "1800000000999", senderUid: "mia", recipientUid: "me", senderPetName: "Pip",
    senderPetSpecies: "PIP", senderOwnerLabel: "Mia", senderAvatarStyle: "a|b", type: "HUG", note: "Hi",
  });
});

test("the longest visit fits into one message", () => {
  const long = { ...visit, note: "😀".repeat(50), senderPetName: "ş".repeat(24), senderOwnerLabel: "ş".repeat(40), senderAvatarStyle: "x".repeat(80), senderMood: "MOTIVATED" };
  assert.ok(Buffer.byteLength(JSON.stringify(dataOf("v".repeat(128), long))) < 4096);
});

test("a friend request tells who asks, and the asker cannot send it to somebody else", () => {
  assert.deepEqual(requestDataOf({
    recipientUid: "me", fromUid: "mia", friendCode: "PAW123", petName: "Pip", petSpecies: "PIP", ownerLabel: "Mia",
    avatarStyle: "a|b", createdAt: { seconds: 1800000000, nanoseconds: 1_000_000 }, updatedAt: {},
  }), {
    kind: "friend_request", recipientUid: "me", createdAt: "1800000000001", fromUid: "mia", petName: "Pip",
    petSpecies: "PIP", ownerLabel: "Mia", avatarStyle: "a|b",
  });
});

test("every phone of the recipient is told at once, and phones without the app are forgotten", async () => {
  const db = fakeDb(["phone", "removed", "broken"]);
  const messaging = fakeMessaging({ removed: "messaging/installation-id-not-registered", broken: "messaging/internal-error" });
  const result = await tellPhones(db, messaging, dataOf("v1", visit));
  assert.deepEqual(db.asked, ["users/me/devices"]);
  assert.deepEqual(messaging.sent[0].fids, ["phone", "removed", "broken"]);
  assert.equal(messaging.sent[0].android.priority, "high");
  assert.deepEqual(db.deleted, ["removed"]);
  assert.deepEqual(result, { told: 1, errors: ["messaging/internal-error"] });
});

test("nothing is sent to somebody without a phone", async () => {
  const messaging = fakeMessaging({});
  assert.deepEqual(await tellPhones(fakeDb([]), messaging, dataOf("v1", visit)), { told: 0, errors: [] });
  assert.equal(messaging.sent.length, 0);
});

function familyDb(memberUids, blocks = []) {
  const db = fakeDb(["phone"]);
  db.doc = (path) => ({ path, get: async () => ({ data: () => memberUids && { name: "Aile", memberUids } }) });
  db.getAll = async (...refs) => refs.map(({ path }) => ({ exists: blocks.includes(path) }));
  return db;
}
const gran = { uid: "gran", familyCode: "AHMET234", petName: "Lulu", petSpecies: "LULU", ownerLabel: "Gran", friendCode: "AAA111", createdAt: { seconds: 1800000000, nanoseconds: 0 } };

test("the whole family hears that somebody is fine, except the person and whoever has a block", async () => {
  const messaging = fakeMessaging({});
  const db = familyDb(["gran", "mia", "leo", "max", "zoe"], ["users/leo/blocks/gran", "users/gran/blocks/max"]);
  assert.deepEqual(await tellFamily(db, messaging, "family_ok", "AHMET234", gran), { told: 2, errors: [] });
  assert.deepEqual(db.asked, ["users/mia/devices", "users/zoe/devices"]);
  assert.deepEqual(messaging.sent[0].data, {
    kind: "family_ok", familyName: "Aile", uid: "gran", createdAt: "1800000000000", petName: "Lulu", petSpecies: "LULU",
    ownerLabel: "Gran", recipientUid: "mia",
  });
});

test("who left the family is not heard any more, and who was let in does not ask any more", async () => {
  const messaging = fakeMessaging({});
  const nothing = { told: 0, errors: [] };
  const request = { ...gran, uid: undefined, fromUid: "gran" };
  assert.deepEqual(await tellFamily(familyDb(["mia"]), messaging, "family_ok", "A", gran), nothing);
  assert.deepEqual(await tellFamily(familyDb(null), messaging, "family_ok", "A", gran), nothing);
  assert.deepEqual(await tellFamily(familyDb(["gran"]), messaging, "family_ok", "A", gran), nothing);
  assert.deepEqual(await tellFamily(familyDb(["mia", "gran"]), messaging, "family_request", "A", request), nothing);
  assert.deepEqual(await tellFamily(familyDb(["mia"]), messaging, "family_request", "A", request), { told: 1, errors: [] });
});

test("the server listens to the database of the app", () => {
  const { database } = JSON.parse(fs.readFileSync(path.join(__dirname, "../firebase.json"), "utf8")).firestore[0];
  assert.ok(fs.readFileSync(path.join(__dirname, "index.js"), "utf8").includes(`const DATABASE = "${database}"`));
});
