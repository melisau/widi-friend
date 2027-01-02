const DAY_MS = 24 * 60 * 60 * 1000;
const MAX_PHONES = 20;
const GONE = "messaging/installation-id-not-registered";

/** Everything the phone needs to show the visit without asking the server. Only texts are allowed. */
function dataOf(visitId, visit) {
  const data = { kind: "visit", id: visitId, createdAt: String(millisOf(visit.createdAt)) };
  for (const key of [
    "senderUid", "recipientUid", "senderPetName", "senderPetSpecies", "senderOwnerLabel",
    "senderAvatarStyle", "senderMood", "type", "note",
  ]) {
    if (typeof visit[key] === "string") data[key] = visit[key];
  }
  return data;
}

/** The same for a friend request. Everything in it was written by the one who asks, except who is asked. */
function requestDataOf(request) {
  const data = { kind: "friend_request", recipientUid: request.recipientUid, createdAt: String(millisOf(request.createdAt)) };
  for (const key of ["fromUid", "petName", "petSpecies", "ownerLabel", "avatarStyle"]) {
    if (typeof request[key] === "string") data[key] = request[key];
  }
  return data;
}

/** "I'm fine" or a request to join, for the family [familyName]. Who it goes to comes later. */
function familyDataOf(kind, familyName, entry) {
  const data = { kind, familyName, uid: entry.uid ?? entry.fromUid, createdAt: String(millisOf(entry.createdAt)) };
  for (const key of ["petName", "petSpecies", "ownerLabel", "avatarStyle"]) {
    if (typeof entry[key] === "string") data[key] = entry[key];
  }
  return data;
}

/** Cut off like Timestamp.toDate() on the phone, not rounded: the phone compares the two. */
function millisOf(timestamp) {
  return timestamp.seconds * 1000 + Math.floor(timestamp.nanoseconds / 1e6);
}

/** Sends [data] to every phone of its recipient and forgets the phones that no longer have the app. */
async function tellPhones(db, messaging, data) {
  const devices = await db.collection(`users/${data.recipientUid}/devices`)
    .orderBy("updatedAt", "desc").limit(MAX_PHONES).get();
  if (devices.empty) return { told: 0, errors: [] };

  const answer = await messaging.sendEachForMulticast({
    fids: devices.docs.map((device) => device.id),
    data,
    // High wakes a sleeping phone. What is older than a day is not announced any more.
    android: { priority: "high", ttl: DAY_MS },
  });
  const codes = answer.responses.map((response) => (response.success ? null : response.error?.code ?? "unknown"));
  await Promise.all(devices.docs.filter((_, i) => codes[i] === GONE).map((device) => device.ref.delete()));
  return { told: answer.successCount, errors: codes.filter((code) => code && code !== GONE) };
}

/**
 * Sends [entry] of somebody to the phones of the family [code]. Nobody hears of a person with whom they
 * have a block, in either direction: the app shows them nothing of each other either.
 */
async function tellFamily(db, messaging, kind, code, entry) {
  const family = (await db.doc(`families/${code}`).get()).data();
  const uid = entry.uid ?? entry.fromUid;
  const isMember = family?.memberUids.includes(uid);
  // Left, removed, let in or the group is gone in the meantime
  if (!family || isMember !== (kind === "family_ok")) return { told: 0, errors: [] };

  const others = family.memberUids.filter((other) => other !== uid);
  if (others.length === 0) return { told: 0, errors: [] };
  const blocks = await db.getAll(...others.flatMap((other) => [
    db.doc(`users/${other}/blocks/${uid}`), db.doc(`users/${uid}/blocks/${other}`),
  ]));
  const data = familyDataOf(kind, family.name, entry);
  const results = await Promise.all(others
    .filter((_, i) => !blocks[2 * i].exists && !blocks[2 * i + 1].exists)
    .map((recipientUid) => tellPhones(db, messaging, { ...data, recipientUid })));
  return { told: results.reduce((sum, { told }) => sum + told, 0), errors: results.flatMap(({ errors }) => errors) };
}

module.exports = { dataOf, requestDataOf, familyDataOf, tellPhones, tellFamily };
