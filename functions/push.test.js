const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { dataOf, tellPhones } = require("./push");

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

test("every phone of the recipient is told at once, and phones without the app are forgotten", async () => {
  const db = fakeDb(["phone", "removed", "broken"]);
  const messaging = fakeMessaging({ removed: "messaging/installation-id-not-registered", broken: "messaging/internal-error" });
  const result = await tellPhones(db, messaging, "v1", visit);
  assert.deepEqual(db.asked, ["users/me/devices"]);
  assert.deepEqual(messaging.sent[0].fids, ["phone", "removed", "broken"]);
  assert.equal(messaging.sent[0].android.priority, "high");
  assert.deepEqual(db.deleted, ["removed"]);
  assert.deepEqual(result, { told: 1, errors: ["messaging/internal-error"] });
});

test("nothing is sent to somebody without a phone", async () => {
  const messaging = fakeMessaging({});
  assert.deepEqual(await tellPhones(fakeDb([]), messaging, "v1", visit), { told: 0, errors: [] });
  assert.equal(messaging.sent.length, 0);
});

test("the function listens to the database of the app", () => {
  const { database } = JSON.parse(fs.readFileSync(path.join(__dirname, "../firebase.json"), "utf8")).firestore[0];
  const { tellAboutVisit } = require("./index");
  const trigger = tellAboutVisit.__endpoint.eventTrigger;
  assert.equal(trigger.eventFilters.database, database);
  assert.equal(trigger.eventFilterPathPatterns.document, "interactions/{visitId}");
});
