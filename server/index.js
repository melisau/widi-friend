const fs = require("node:fs");
const path = require("node:path");
const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { listenForVisits, listenForRequests } = require("./listen");
const { dataOf, requestDataOf, tellPhones } = require("./push");

// The same database as in firebase.json and in the app
const DATABASE = "ai-studio-android-pawsy-caa1b7af-1beb-48c1-bcd9-3a54e2e460e6";
const RENEW_MS = 6 * 60 * 60 * 1000;

// systemd gives the key and the folder (install.sh)
const KEY_FILE = path.join(process.env.CREDENTIALS_DIRECTORY ?? __dirname, "firebase-key.json");
const STATE_DIR = process.env.STATE_DIRECTORY ?? __dirname;

function storeIn(name) {
  const file = path.join(STATE_DIR, name);
  return {
    read() {
      try {
        return Number(fs.readFileSync(file, "utf8")) || null;
      } catch {
        return null;
      }
    },
    write: (until) => fs.writeFileSync(file, String(until)),
  };
}

/** Never the names or the note of a visit, or who asks whom. */
const report = (error) => console.error("Hata:", error.code ?? error.name ?? "bilinmiyor");

async function main() {
  const app = initializeApp({ credential: cert(KEY_FILE) });
  const db = getFirestore(app, DATABASE);
  const messaging = getMessaging(app);

  // Fails now and not at the first visit if the key may not do it. Nothing is sent.
  await messaging.send({ topic: "check", data: { kind: "check" } }, true);
  const phones = (await db.collectionGroup("devices").count().get()).data().count;
  console.log(`Hazır. Kayıtlı telefon: ${phones}`);

  async function send(what, data) {
    const { told, errors } = await tellPhones(db, messaging, data);
    console.log(`${what}: ${told} telefona haber verildi${errors.length > 0 ? `, hata: ${errors.join(", ")}` : ""}`);
  }

  const visits = listenForVisits({
    db, store: storeIn("told-until"), onError: report,
    tell: (id, visit) => send("Ziyaret", dataOf(id, visit)),
  });
  setInterval(visits.renew, RENEW_MS);

  // Not renewed: every start reads all open requests
  listenForRequests({
    db, store: storeIn("requests-told-until"), onError: report,
    tell: (_key, request) => send("Arkadaşlık isteği", requestDataOf(request)),
  });
}

main().catch((error) => {
  report(error);
  console.error(error.message);
  process.exit(1); // systemd starts it again
});
