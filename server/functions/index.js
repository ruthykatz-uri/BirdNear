// The server side of BirdNear: five small functions that run in Firebase.
const { initializeApp } = require('firebase-admin/app');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { getMessaging } = require('firebase-admin/messaging');
const { getStorage } = require('firebase-admin/storage');
const { getAuth } = require('firebase-admin/auth');
const { onDocumentCreated } = require('firebase-functions/v2/firestore');
const { onCall, HttpsError } = require('firebase-functions/v2/https');
const { defineSecret, defineString, defineInt } = require('firebase-functions/params');
const logger = require('firebase-functions/logger');
const { geohashQueryBounds, geohashForLocation } = require('geofire-common');
const logic = require('./logic');

initializeApp();
const db = getFirestore();

// Secrets stay on the server and never reach the phones. Set them with
// "firebase functions:secrets:set EBIRD_API_KEY" (and the same for GEMINI_API_KEY).
const ebirdKey = defineSecret('EBIRD_API_KEY');
const geminiKey = defineSecret('GEMINI_API_KEY');
const geminiModel = defineString('GEMINI_MODEL', { default: 'gemini-3.8-flash' });
// The online AI costs money for every question, so there are limits.
const perUserPerDay = defineInt('AI_CALLS_PER_USER_PER_DAY', { default: 10 });
const allUsersPerDay = defineInt('AI_CALLS_PER_DAY', { default: 200 });

const LARGEST_RADIUS_KM = 50;

/** Sends an alert to the users who are close to a new sighting. */
exports.onSightingCreated = onDocumentCreated('sightings/{sightingId}', async (event) => {
  const sighting = event.data.data();
  if (sighting.lat == null) {
    return;
  }
  // Only users in the squares around the sighting are read, not all of them.
  const bounds = geohashQueryBounds([sighting.lat, sighting.lng], LARGEST_RADIUS_KM * 1000);
  const answers = await Promise.all(bounds.map(([from, to]) =>
    db.collection('users').orderBy('geohash').startAt(from).endAt(to).get()));
  const users = answers.flatMap((answer) => answer.docs.map((d) => ({ uid: d.id, ...d.data() })));

  const messaging = getMessaging();
  await Promise.all(logic.usersToAlert(sighting, users).map((user) => messaging.send({
    token: user.fcmToken,
    // The phone writes the notification itself, in its own language.
    data: {
      sightingId: event.params.sightingId,
      // The phone drops posts of people its user blocked.
      userId: sighting.userId,
      speciesCode: sighting.speciesCode,
      nameEn: sighting.nameEn || sighting.scientificName,
      nameHe: sighting.nameHe || '',
      lat: String(sighting.lat),
      lng: String(sighting.lng),
    },
    android: { priority: 'high' },
  }).catch((error) => logger.warn('Could not alert a user', error.code))));
});

/** Counts reports, and hides a post when enough different users reported it. */
exports.onReport = onDocumentCreated('reports/{reportId}', async (event) => {
  const sighting = db.collection('sightings').doc(event.data.data().sightingId);
  await db.runTransaction(async (transaction) => {
    const current = await transaction.get(sighting);
    if (!current.exists) {
      return;
    }
    // The phone that reports counts too, so count the reports themselves and never go back.
    const reports = await transaction.get(
      db.collection('reports').where('sightingId', '==', sighting.id));
    const count = Math.max(current.data().reportCount || 0, reports.size);
    transaction.update(sighting, { reportCount: count, hidden: count >= logic.REPORTS_TO_HIDE });
  });
});

/** Recent eBird sightings near a place. The answer is kept for an hour, to be kind to eBird. */
exports.ebirdNearby = onCall({ secrets: [ebirdKey] }, async (request) => {
  if (!request.auth) {
    throw new HttpsError('unauthenticated', 'Sign in first');
  }
  const { lat, lng, radiusKm, language } = request.data || {};
  if (!(Math.abs(lat) <= 90 && Math.abs(lng) <= 180)) {
    throw new HttpsError('invalid-argument', 'A place is needed');
  }
  const radius = Math.max(1, Math.min(LARGEST_RADIUS_KM, Math.round(radiusKm || 10)));
  const locale = language === 'he' ? 'he' : 'en';
  const key = `${geohashForLocation([lat, lng], 5)}_${radius}_${locale}`;
  const cache = db.collection('ebirdCache').doc(key);
  const cached = await cache.get();
  if (cached.exists && Date.now() - cached.data().fetchedAt < 60 * 60 * 1000) {
    return { observations: cached.data().observations };
  }

  const url = 'https://api.ebird.org/v2/data/obs/geo/recent'
    + `?lat=${lat.toFixed(2)}&lng=${lng.toFixed(2)}&dist=${radius}&back=7&sppLocale=${locale}`;
  const answer = await fetch(url, { headers: { 'x-ebirdapitoken': ebirdKey.value() } });
  if (!answer.ok) {
    logger.error('eBird answered', answer.status);
    throw new HttpsError('unavailable', 'eBird is not available');
  }
  const observations = logic.fromEbird(await answer.json()).slice(0, 200);
  await cache.set({ observations, fetchedAt: Date.now() });
  return { observations };
});

/** Asks an online AI about a photo or a sound the phone was not sure about. */
exports.identifyOnline = onCall({ secrets: [geminiKey] }, async (request) => {
  if (!request.auth) {
    throw new HttpsError('unauthenticated', 'Sign in first');
  }
  const { kind, data } = request.data || {};
  if (!['audio', 'image'].includes(kind) || typeof data !== 'string' || data.length > 900_000) {
    throw new HttpsError('invalid-argument', 'Send a short sound or a small photo');
  }
  await countAiCall(request.auth.uid);

  const url = `https://generativelanguage.googleapis.com/v1beta/models/${geminiModel.value()}`
    + ':generateContent';
  const answer = await fetch(url, {
    method: 'POST',
    headers: { 'content-type': 'application/json', 'x-goog-api-key': geminiKey.value() },
    body: JSON.stringify({
      contents: [{
        parts: [
          { inline_data: { mime_type: kind === 'audio' ? 'audio/wav' : 'image/jpeg', data } },
          { text: logic.identifyPrompt(kind) },
        ],
      }],
    }),
  });
  if (!answer.ok) {
    logger.error('The online AI answered', answer.status);
    throw new HttpsError('unavailable', 'The online AI is not available');
  }
  const body = await answer.json();
  const text = body.candidates?.[0]?.content?.parts?.map((p) => p.text || '').join('');
  return { guesses: logic.readGuesses(text) };
});

/** Removes a user and everything they left on the server. Google Play requires that apps offer it. */
exports.deleteAccount = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError('unauthenticated', 'Sign in first');
  }
  const { uid } = request.auth;
  for (const collection of ['sightings', 'reports']) {
    const theirs = await db.collection(collection).where('userId', '==', uid).get();
    await Promise.all(theirs.docs.map((d) => d.ref.delete()));
  }
  await getStorage().bucket().deleteFiles({ prefix: `media/${uid}/` });
  await db.recursiveDelete(db.collection('users').doc(uid));
  // Last, so that if something above fails the user can try again.
  await getAuth().deleteUser(uid);
  return { deleted: true };
});

/** Counts today's questions, and refuses when a limit is reached. */
async function countAiCall(uid) {
  const today = new Date().toISOString().slice(0, 10);
  const mine = db.collection('usage').doc(`${today}_${uid}`);
  const everyone = db.collection('usage').doc(today);
  await db.runTransaction(async (transaction) => {
    const [a, b] = await transaction.getAll(mine, everyone);
    if ((a.data()?.calls || 0) >= perUserPerDay.value()
        || (b.data()?.calls || 0) >= allUsersPerDay.value()) {
      throw new HttpsError('resource-exhausted', 'No more online questions today');
    }
    transaction.set(mine, { calls: FieldValue.increment(1) }, { merge: true });
    transaction.set(everyone, { calls: FieldValue.increment(1) }, { merge: true });
  });
}
