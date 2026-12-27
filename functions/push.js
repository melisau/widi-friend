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

/** Cut off like Timestamp.toDate() on the phone, not rounded: the phone compares the two. */
function millisOf(timestamp) {
  return timestamp.seconds * 1000 + Math.floor(timestamp.nanoseconds / 1e6);
}

/** Tells every phone of the recipient about [visit] and forgets the phones that no longer have the app. */
async function tellPhones(db, messaging, visitId, visit) {
  const devices = await db.collection(`users/${visit.recipientUid}/devices`)
    .orderBy("updatedAt", "desc").limit(MAX_PHONES).get();
  if (devices.empty) return { told: 0, errors: [] };

  const answer = await messaging.sendEachForMulticast({
    fids: devices.docs.map((device) => device.id),
    data: dataOf(visitId, visit),
    // High wakes a sleeping phone. A visit older than a day is not announced any more.
    android: { priority: "high", ttl: DAY_MS },
  });
  const codes = answer.responses.map((response) => (response.success ? null : response.error?.code ?? "unknown"));
  await Promise.all(devices.docs.filter((_, i) => codes[i] === GONE).map((device) => device.ref.delete()));
  return { told: answer.successCount, errors: codes.filter((code) => code && code !== GONE) };
}

module.exports = { dataOf, tellPhones };
