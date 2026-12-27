const { Timestamp } = require("firebase-admin/firestore");

const DAY_MS = 24 * 60 * 60 * 1000;
/** A visit can become visible a little later than one with a younger time. */
const OVERLAP_MS = 60 * 1000;

/**
 * Calls [tell] once for each new visit. [store] remembers up to when that was done, so that visits from
 * while the server was off are made up for. The very first start leaves everything older alone.
 */
function listenForVisits({ db, store, tell, onError, now = Date.now, retryDelays = [2_000, 10_000] }) {
  const told = new Map(); // id to time, only as far back as the query looks
  let until = store.read() ?? now();
  store.write(until);
  let queue = Promise.resolve();

  async function handle(id, visit) {
    const at = visit.createdAt.toMillis();
    // Opened in the app already, or looked at before
    if (visit.status === "SENT" && !told.has(id)) {
      told.set(id, at);
      for (let i = 0; ; i++) {
        try {
          await tell(id, visit);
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
    // Phones do not announce visits that are older than a day
    const from = Math.max(until, now() - DAY_MS) - OVERLAP_MS;
    for (const [id, at] of told) if (at < from) told.delete(id);
    return db.collection("interactions")
      .where("createdAt", ">", Timestamp.fromMillis(from))
      .orderBy("createdAt")
      .onSnapshot((snapshot) => {
        for (const change of snapshot.docChanges()) {
          if (change.type !== "added") continue;
          const { id } = change.doc;
          const visit = change.doc.data();
          queue = queue.then(() => handle(id, visit)).catch(onError);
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
  /** Starts the query again from the newest visit, so that it does not grow without an end. */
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

module.exports = { listenForVisits };
