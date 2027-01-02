const { Timestamp } = require("firebase-admin/firestore");

const DAY_MS = 24 * 60 * 60 * 1000;
/** A visit can become visible a little later than one with a younger time. */
const OVERLAP_MS = 60 * 1000;

/** Calls [tell] with the id and the data of each new visit. */
const listenForVisits = ({ db, ...rest }) => listen({
  ...rest,
  query: (from) => db.collection("interactions").where("createdAt", ">", Timestamp.fromMillis(from)).orderBy("createdAt"),
  keyOf: (doc) => doc.id,
  entryOf: (doc) => doc.data(),
  isWaiting: (visit) => visit.status === "SENT", // not opened in the app already
});

/** Calls [tell] with the key and the card of each member of a family who says "I'm fine". */
const listenForOks = ({ db, ...rest }) => listen({
  ...rest,
  query: (from) => db.collection("familyMembers").where("okAt", ">", Timestamp.fromMillis(from)).orderBy("okAt"),
  // The same card says it again and again; any other change of it is nothing new
  types: ["added", "modified"],
  keyOf: (doc) => `${doc.id}@${doc.data().okAt.toMillis()}`,
  entryOf: (doc) => ({ ...doc.data(), createdAt: doc.data().okAt }),
  isWaiting: () => true,
});

/**
 * Calls [tell] with the key and the data of each new friend request. They lie below the person who was
 * asked, and looking for the new ones only would need an index that somebody has to set up. Answered
 * requests are deleted, so reading all of them stays small.
 */
const listenForRequests = (options) => listenToInboxes("friendRequests", "recipientUid", options);

/** The same for people who want to join a family group. */
const listenForJoinRequests = (options) => listenToInboxes("joinRequests", "familyCode", options);

/** [owner] is the name under which [tell] finds the id of the person or the family that was asked. */
const listenToInboxes = (collection, owner, { db, ...rest }) => listen({
  ...rest,
  query: () => db.collectionGroup(collection),
  // Who was declined can ask again, in the same place
  keyOf: (doc) => `${doc.ref.path}@${doc.data().createdAt.toMillis()}`,
  entryOf: (doc) => ({ ...doc.data(), [owner]: doc.ref.parent.parent.id }),
  isWaiting: () => true,
});

/**
 * Calls [tell] once for everything new that [query] finds. [store] remembers up to when that was done, so
 * that what came while the server was off is made up for. The very first start leaves everything older alone.
 */
function listen({ query, types = ["added"], keyOf, entryOf, isWaiting, store, tell, onError, now = Date.now, retryDelays = [2_000, 10_000] }) {
  const told = new Map(); // key to time, only as far back as the query looks
  let until = store.read() ?? now();
  store.write(until);
  let queue = Promise.resolve();

  async function handle(doc, from) {
    const id = keyOf(doc);
    const entry = entryOf(doc);
    const at = entry.createdAt.toMillis();
    if (at <= from) return;
    if (isWaiting(entry) && !told.has(id)) {
      told.set(id, at);
      for (let i = 0; ; i++) {
        try {
          await tell(id, entry);
          break;
        } catch (error) {
          onError(error);
          if (i >= retryDelays.length) break; // the phone finds it with its regular check
          await new Promise((resolve) => setTimeout(resolve, retryDelays[i]));
        }
      }
    }
    if (at > until) {
      until = at;
      store.write(until);
    }
  }

  function start() {
    // Phones do not announce what is older than a day
    const from = Math.max(until, now() - DAY_MS) - OVERLAP_MS;
    for (const [id, at] of told) if (at < from) told.delete(id);
    return query(from).onSnapshot((snapshot) => {
      for (const change of snapshot.docChanges()) {
        if (!types.includes(change.type)) continue;
        queue = queue.then(() => handle(change.doc, from)).catch(onError);
      }
    }, fail);
  }

  let restart = null;
  // The library reconnects by itself. This is only for errors that it gives up on.
  function fail(error) {
    onError(error);
    clearTimeout(restart);
    restart = setTimeout(renew, 30_000);
  }

  let stop = start();
  /** Starts the query again from the newest entry, so that it does not grow without an end. */
  function renew() {
    clearTimeout(restart);
    stop();
    stop = start();
  }

  return {
    renew,
    idle: () => queue,
    stop: () => {
      clearTimeout(restart);
      stop();
    },
  };
}

module.exports = { listenForVisits, listenForRequests, listenForOks, listenForJoinRequests };
