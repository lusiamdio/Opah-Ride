const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const RIDER_UID = "rider_mariana";
const DRIVER_UID = "driver_paulo";
const STRANGER_UID = "stranger_xyz";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles, trips, or rides", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(RIDER_UID).get());
  await assertFails(db.collection("rides").where("status", "==", "SEARCHING").get());
  await assertFails(
    db.collection("users").doc(RIDER_UID).collection("sos_incidents").doc("sos_1").set({
      userId: RIDER_UID,
      role: "PASSAGEIRO",
      latitude: -8.839,
      longitude: 13.289,
      actionTaken: "Dial 113",
      status: "RECORDED",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update user profile; stranger is blocked", async () => {
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    riderDb.collection("users").doc(RIDER_UID).set({
      userId: RIDER_UID,
      role: "PASSAGEIRO",
      displayName: "Mariana Neto",
      phone: "+244 923 000 001",
      walletBalanceKz: 18500,
      completedKycIds: ["bi", "carta"],
      fatigueControlEnabled: true,
      onlineMinutesToday: 0,
      preferredPayment: "MULTICAIXA",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    riderDb.collection("users").doc(RIDER_UID).update({
      role: "MOTORISTA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Stranger read/write denied (PII protection)
  await assertFails(strangerDb.collection("users").doc(RIDER_UID).get());
  await assertFails(
    strangerDb.collection("users").doc(RIDER_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Future timestamp denied
  await assertFails(
    riderDb.collection("users").doc(RIDER_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Rider creates trip receipt and updates rating; SOS incident is append-only", async () => {
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    riderDb.collection("users").doc(RIDER_UID).collection("trips").doc("trip_1").set({
      userId: RIDER_UID,
      role: "PASSAGEIRO",
      tripRef: "OP-1001",
      pickupName: "Maianga",
      destinationName: "Talatona",
      categoryLabel: "Comfort",
      paymentLabel: "Multicaixa",
      grossFareKz: 4500,
      commissionKz: 540,
      netDriverKz: 3960,
      distanceKm: 10.5,
      durationMin: 24,
      counterpartyName: "Paulo Cassinda",
      vehicleInfo: "Hyundai Elantra · LD-48-21-HA",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    riderDb.collection("users").doc(RIDER_UID).collection("trips").doc("trip_1").update({
      ratingStars: 5,
      reviewComment: "Viagem tranquila e segura!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid fare edit blocked on trip receipt
  await assertFails(
    riderDb.collection("users").doc(RIDER_UID).collection("trips").doc("trip_1").update({
      grossFareKz: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    riderDb.collection("users").doc(RIDER_UID).collection("sos_incidents").doc("sos_1").set({
      userId: RIDER_UID,
      role: "PASSAGEIRO",
      latitude: -8.8365,
      longitude: 13.236,
      actionTaken: "Ligação 113 Polícia Nacional",
      tripRef: "OP-1001",
      status: "RECORDED",
      createdAt: ts,
    })
  );

  // SOS incident cannot be tampered with or deleted
  await assertFails(
    riderDb.collection("users").doc(RIDER_UID).collection("sos_incidents").doc("sos_1").update({
      actionTaken: "Tampered",
    })
  );
  await assertFails(
    riderDb.collection("users").doc(RIDER_UID).collection("sos_incidents").doc("sos_1").delete()
  );
});

test("Shared ride dispatch lifecycle, chat messages, and terminal state lock", async () => {
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    riderDb.collection("rides").doc("ride_1").set({
      riderUid: RIDER_UID,
      participantUids: [RIDER_UID],
      riderFirstName: "Mariana",
      pickupName: "Mutamba",
      destinationName: "Ilha do Cabo",
      pickupLat: -8.8147,
      pickupLng: 13.2344,
      destLat: -8.7867,
      destLng: 13.2248,
      category: "COMFORT",
      paymentMethod: "MULTICAIXA",
      offerFareKz: 3200,
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(driverDb.collection("rides").where("status", "==", "SEARCHING").get());
  await assertFails(driverDb.collection("rides").get());

  // Driver accepts open ride
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      driverUid: DRIVER_UID,
      driverFirstName: "Paulo",
      participantUids: [RIDER_UID, DRIVER_UID],
      driverLat: -8.820,
      driverLng: 13.235,
      driverSpeedKmh: 38,
      driverMotion: "MOVING",
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Chat message allowed for participants, blocked for stranger
  await assertSucceeds(
    riderDb.collection("rides").doc("ride_1").collection("messages").doc("msg_1").set({
      senderUid: RIDER_UID,
      senderName: "Mariana",
      participantUids: [RIDER_UID, DRIVER_UID],
      text: "Estou na Paragem Coberta.",
      createdAt: new Date(Date.now() - 1500),
    })
  );
  await assertFails(
    strangerDb.collection("rides").doc("ride_1").collection("messages").doc("msg_1").get()
  );

  // Complete ride -> terminal lock prevents further edits
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    driverDb.collection("rides").doc("ride_1").update({
      status: "IN_PROGRESS",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
