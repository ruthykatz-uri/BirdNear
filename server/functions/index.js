// The server side of BirdNear: four small functions that run in Firebase.
const { initializeApp } = require('firebase-admin/app');
const { getDatabase } = require('firebase-admin/database');
const { getMessaging } = require('firebase-admin/messaging');
const { getStorage } = require('firebase-admin/storage');
const { getAuth } = require('firebase-admin/auth');
const { onValueCreated } = require('firebase-functions/v2/database');
const { onCall, HttpsError } = require('firebase-functions/v2/https');
const { defineSecret, defineString, defineInt } = require('firebase-functions/params');
const logger = require('firebase-functions/logger');
const { geohashQueryBounds, geohashForLocation } = require('geofire-common');
const logic = require('./logic');

initializeApp();
const db = getDatabase();

// Secrets stay on the server and never reach the phones. Set them with
// "firebase functions:secrets:set EBIRD_API_KEY" (and the same for GEMINI_API_KEY).
const ebirdKey = defineSecret('EBIRD_API_KEY');
const geminiKey = defineSecret('GEMINI_API_KEY');
const geminiModel = defineString('GEMINI_MODEL', { default: 'gemini-3.8-flash' });
// The online AI costs money for every question, so there are limits.
const perUserPerDay = defineInt('AI_CALLS_PER_USER_PER_DAY', { default: 10 });
const allUsersPerDay = defineInt('AI_CALLS_PER_DAY', { default: 200 });

const LARGEST_RADIUS_KM = 50;
// A function that watches the database must run where the database is.
const DATABASE_REGION = 'europe-west1';

/** Sends an alert to the users who are close to a new sighting. */
exports.onSightingCreated = onValueCreated({
  ref: '/sightings/{sightingId}',
  region: DATABASE_REGION,
}, async (event) => {
  const sighting = event.data.val();
  if (sighting.lat == null) {
    return;
  }
  // Only users in the squares around the sighting are read, not all of them.
  const bounds = geohashQueryBounds([sighting.lat, sighting.lng], LARGEST_RADIUS_KM * 1000);
  const answers = await Promise.all(bounds.map(([from, to]) =>
    db.ref('users').orderByChild('geohash').startAt(from).endAt(to).get()));
  const users = answers.flatMap((answer) =>
    Object.entries(answer.val() ?? {}).map(([uid, user]) => ({ uid, ...user })));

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
  const cache = db.ref(`ebirdCache/${key}`);
  const cached = (await cache.get()).val();
  if (cached && Date.now() - cached.fetchedAt < 60 * 60 * 1000) {
    return { observations: cached.observations ?? [] }; // An empty list is not saved at all.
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
  for (const list of ['sightings', 'reports']) {
    const theirs = await db.ref(list).orderByChild('userId').equalTo(uid).get();
    await Promise.all(Object.keys(theirs.val() ?? {}).map((key) => db.ref(list).child(key).remove()));
  }
  await getStorage().bucket().deleteFiles({ prefix: `media/${uid}/` });
  await db.ref(`users/${uid}`).remove();
  // Last, so that if something above fails the user can try again.
  await getAuth().deleteUser(uid);
  return { deleted: true };
});

/** Counts today's questions, and refuses when a limit is reached. */
async function countAiCall(uid) {
  const today = new Date().toISOString().slice(0, 10);
  const { committed } = await db.ref(`usage/${today}`).transaction((usage) => {
    const all = usage?.all ?? 0;
    const mine = usage?.users?.[uid] ?? 0;
    if (mine >= perUserPerDay.value() || all >= allUsersPerDay.value()) {
      return undefined; // Changes nothing.
    }
    return { all: all + 1, users: { ...usage?.users, [uid]: mine + 1 } };
  });
  if (!committed) {
    throw new HttpsError('resource-exhausted', 'No more online questions today');
  }
}
