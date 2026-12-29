// Runs against the Firebase emulators: checks who may do what.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertSucceeds, assertFails } =
  require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc, updateDoc, writeBatch, deleteDoc, getDocs, collection, query, where } =
  require('firebase/firestore');
const { ref, uploadBytes } = require('firebase/storage');

const read = (name) => fs.readFileSync(path.join(__dirname, '..', name), 'utf8');
let env;

const account = (uid) => env.authenticatedContext(uid,
  { firebase: { sign_in_provider: 'google.com' } });
const anonymous = (uid) => env.authenticatedContext(uid,
  { firebase: { sign_in_provider: 'anonymous' } });

const post = (uid, changes = {}) => ({
  speciesCode: 'hoopoe', scientificName: 'Upupa epops', nameEn: 'Eurasian Hoopoe', nameHe: null,
  confidence: 0.9, source: 'SOUND', timestamp: Date.now(), lat: 32.1, lng: 34.8, geohash: 'sv8wr',
  userId: uid, userName: 'Dana', photoUrl: null, audioUrl: `media/${uid}/s1.wav`,
  reportCount: 0, hidden: false, ...changes,
});

test.before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-birdnear',
    firestore: { rules: read('firestore.rules') },
    storage: { rules: read('storage.rules') },
  });
});
test.after(() => env.cleanup());
test.beforeEach(() => env.clearFirestore());

test('only a real account may post', async () => {
  await assertSucceeds(setDoc(doc(account('a').firestore(), 'sightings/s1'), post('a')));
  await assertFails(setDoc(doc(anonymous('b').firestore(), 'sightings/s2'),
    post('b', { audioUrl: null })));
});

test('a post must be honest about its owner, place and files', async () => {
  const db = account('a').firestore();
  const bad = [
    { userId: 'b' }, { lat: 32.123456 }, { lat: 200 }, { hidden: true }, { reportCount: -5 },
    { confidence: 2 }, { source: 'X' }, { extra: 1 }, { audioUrl: 'media/b/s1.wav' },
    { speciesCode: 'Buy now!' }, { userName: 'x'.repeat(41) }, { timestamp: Date.now() + 3600_000 },
  ];
  for (const change of bad) {
    await assertFails(setDoc(doc(db, 'sightings/s1'), post('a', change)));
  }
  await assertSucceeds(setDoc(doc(db, 'sightings/s1'),
    post('a', { lat: null, lng: null, geohash: null, audioUrl: null })));
});

test('others read a post, cannot change it, and do not see hidden ones', async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), 'sightings/s1'), post('a'));
    await setDoc(doc(context.firestore(), 'sightings/s2'), post('a', { hidden: true }));
  });
  const other = anonymous('b').firestore();
  await assertSucceeds(getDoc(doc(other, 'sightings/s1')));
  await assertFails(getDoc(doc(other, 'sightings/s2')));
  await assertFails(getDocs(collection(other, 'sightings')));
  const visible = await assertSucceeds(
    getDocs(query(collection(other, 'sightings'), where('hidden', '==', false))));
  assert.strictEqual(visible.size, 1);
  await assertFails(updateDoc(doc(other, 'sightings/s1'), { reportCount: 9 }));
  await assertFails(deleteDoc(doc(other, 'sightings/s1')));
  await assertSucceeds(deleteDoc(doc(account('a').firestore(), 'sightings/s1')));
});

test('each user reports a post once, as themselves', async () => {
  await env.withSecurityRulesDisabled((context) =>
    setDoc(doc(context.firestore(), 'sightings/s1'), post('a')));
  const db = account('b').firestore();
  const report = { sightingId: 's1', userId: 'b', reason: 'abusive', createdAt: Date.now() };
  await assertFails(setDoc(doc(db, 'reports/s1_b'), { ...report, createdAt: 'x' }));
  await assertSucceeds(setDoc(doc(db, 'reports/s1_b'), report));
  await assertFails(setDoc(doc(db, 'reports/s1_b'), report));
  await assertFails(setDoc(doc(db, 'reports/s1_c'), { ...report, userId: 'c' }));
});

test('three reports hide a post, and nobody can cheat with the count', async () => {
  await env.withSecurityRulesDisabled((context) =>
    setDoc(doc(context.firestore(), 'sightings/s1'), post('a')));
  const report = (context, uid, change, withReport = true) => {
    const db = context.firestore();
    const batch = writeBatch(db);
    if (withReport) {
      batch.set(doc(db, `reports/s1_${uid}`),
        { sightingId: 's1', userId: uid, reason: 'wrong', createdAt: Date.now() });
    }
    batch.update(doc(db, 'sightings/s1'), change);
    return batch.commit();
  };
  const first = { reportCount: 1, hidden: false };
  await assertFails(report(account('b'), 'b', first, false));
  await assertFails(report(anonymous('b'), 'b', first));
  await assertFails(report(account('b'), 'b', { reportCount: 3, hidden: true }));
  await assertFails(report(account('b'), 'b', { reportCount: 1, hidden: true }));
  await assertFails(report(account('b'), 'b', { ...first, nameEn: 'Changed' }));
  await assertSucceeds(report(account('b'), 'b', first));
  await assertFails(report(account('b'), 'b', { reportCount: 2, hidden: false }));
  await assertFails(report(account('b'), 'b', { reportCount: 2, hidden: false }, false));
  await assertSucceeds(report(account('c'), 'c', { reportCount: 2, hidden: false }));
  await assertFails(report(account('d'), 'd', { reportCount: 3, hidden: false }));
  await assertSucceeds(report(account('d'), 'd', { reportCount: 3, hidden: true }));
  await assertFails(getDoc(doc(account('b').firestore(), 'sightings/s1')));
  await assertSucceeds(getDoc(doc(account('a').firestore(), 'sightings/s1')));
});

test('a user can find and delete everything they shared, without the functions', async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), 'sightings/s1'), post('a'));
    await setDoc(doc(context.firestore(), 'sightings/s2'), post('a', { hidden: true }));
    await setDoc(doc(context.firestore(), 'users/a'), { alertRadiusKm: 10 });
  });
  const mine = (uid) => query(collection(account(uid).firestore(), 'sightings'),
    where('userId', '==', 'a'));
  await assertFails(getDocs(mine('b')));
  const posts = await assertSucceeds(getDocs(mine('a')));
  assert.strictEqual(posts.size, 2);
  for (const found of posts.docs) {
    await assertSucceeds(deleteDoc(found.ref));
  }
  await assertSucceeds(deleteDoc(doc(account('a').firestore(), 'users/a')));
});

test('a user document is private', async () => {
  const mine = doc(account('a').firestore(), 'users/a');
  await assertSucceeds(setDoc(mine, { displayName: 'Dana', alertRadiusKm: 10, fcmToken: 't' }));
  await assertFails(setDoc(mine, { alertRadiusKm: 500 }));
  for (const change of [{ lat: 'x' }, { fcmToken: 5 }, { alertsOn: 'yes' }]) {
    await assertFails(setDoc(mine, { alertRadiusKm: 10, ...change }));
  }
  await assertFails(getDoc(doc(account('b').firestore(), 'users/a')));
});

test('files go only into the owner folder, with the right type', async () => {
  const upload = (context, name, type) =>
    uploadBytes(ref(context.storage(), name), new Uint8Array([1, 2, 3]), { contentType: type });
  await assertSucceeds(upload(account('a'), 'media/a/s1.wav', 'audio/wav'));
  await assertFails(upload(account('a'), 'media/b/s1.wav', 'audio/wav'));
  await assertFails(upload(account('a'), 'media/a/s1.exe', 'audio/wav'));
  await assertFails(upload(anonymous('c'), 'media/c/s1.wav', 'audio/wav'));
});
