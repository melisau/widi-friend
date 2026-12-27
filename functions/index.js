const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");
const { tellPhones } = require("./push");

// The same database as in firebase.json and in the app
const DATABASE = "ai-studio-android-pawsy-caa1b7af-1beb-48c1-bcd9-3a54e2e460e6";

const app = initializeApp();

// Few instances, so that a mistake or a flood of visits cannot become expensive
exports.tellAboutVisit = onDocumentCreated(
  { document: "interactions/{visitId}", database: DATABASE, maxInstances: 3 },
  async (event) => {
    if (!event.data) return;
    const result = await tellPhones(getFirestore(app, DATABASE), getMessaging(app), event.params.visitId, event.data.data());
    // Never the names or the note of a visit
    if (result.errors.length > 0) logger.warn("Some phones were not told about a visit", result);
  }
);
