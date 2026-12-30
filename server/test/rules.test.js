// Runs against the Firebase emulators: checks who may do what.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertSucceeds, assertFails } =
  require('@firebase/rules-unit-testing');
const { ref, uploadBytes } = require('firebase/storage');

const read = (name) => fs.readFileSync(path.join(__dirname, '..', name), 'utf8');
let env;

const account = (uid) => env.authenticatedContext(uid,
  { firebase: { sign_in_provider: 'google.com' } });
const anonymous = (uid) => env.authenticatedContext(uid,
  { firebase: { sign_in_provider: 'anonymous' } });

const post = (uid, changes = {}) => {
  const timestamp = changes.timestamp ?? Date.now();
  return {
    speciesCode: 'hoopoe', scientificName: 'Upupa epops', nameEn: 'Eurasian Hoopoe', nameHe: null,
    confidence: 0.9, source: 'SOUND', timestamp, lat: 32.1, lng: 34.8, geohash: 'sv8wr',
    userId: uid, userName: 'Dana', photoUrl: null, audioUrl: `media/${uid}/s1.wav`,
    reportCount: 0, hidden: false, shownAt: timestamp, ...changes,
  };
};
const hiddenPost = (uid) => post(uid, { reportCount: 3, hidden: true, shownAt: null });
const everyone = (db) => db.ref('sightings').orderByChild('shownAt').startAt(1).limitToLast(300);
const save = (values) => env.withSecurityRulesDisabled((context) =>
  context.database().ref().update(values));

test.before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-birdnear',
    database: { rules: read('database.rules.json') },
    storage: { rules: read('storage.rules') },
  });
});
test.after(() => env.cleanup());
test.beforeEach(() => env.clearDatabase());

test('everybody may post, but only a real account with a name', async () => {
  await assertSucceeds(account('a').database().ref('sightings/s1').set(post('a')));
  const guest = anonymous('b').database();
  await assertFails(guest.ref('sightings/s2').set(post('b', { audioUrl: null })));
  await assertFails(guest.ref('sightings/s2').set(post('a', { audioUrl: null, userName: null })));
  await assertSucceeds(guest.ref('sightings/s2')
    .set(post('b', { audioUrl: null, userName: null })));
  await assertFails(guest.ref('sightings/s1').remove());
  await assertSucceeds(guest.ref('sightings').orderByChild('userId').equalTo('b').once('value'));
  await assertSucceeds(guest.ref('sightings/s2').remove());
  await assertFails(env.unauthenticatedContext().database().ref('sightings/s3')
    .set(post('b', { audioUrl: null })));
});

test('a post must be honest about its owner, place and files', async () => {
  const mine = account('a').database().ref('sightings/s1');
  const bad = [
    { userId: 'b' }, { lat: 32.123456 }, { lng: -34.806 }, { lat: 200 }, { hidden: true },
    { reportCount: -5 }, { confidence: 2 }, { source: 'X' }, { extra: 1 },
    { audioUrl: 'media/b/s1.wav' }, { speciesCode: 'Buy now!' }, { userName: 'x'.repeat(41) },
    { timestamp: Date.now() + 3600_000 }, { shownAt: Date.now() + 3600_000 }, { shownAt: null },
    { lat: null }, { geohash: null }, { speciesCode: null }, { nameEn: { a: 1 } },
  ];
  for (const change of bad) {
    await assertFails(mine.set(post('a', change)));
  }
  await assertSucceeds(mine.set(
    post('a', { lat: null, lng: null, geohash: null, audioUrl: null })));
  await assertFails(mine.set(post('a')));
});

test('every rounded place is accepted', async () => {
  const db = account('a').database();
  const values = [0, 0.01, -0.01, 0.29, 1.1, 32.09, 34.78, 57.29, -57.29, 89.99, -89.99, 16.08, -8.2];
  for (const [i, lat] of values.entries()) {
    await assertSucceeds(db.ref(`sightings/p${i}`).set(post('a', { lat, lng: -lat, audioUrl: null })));
  }
  for (const lat of [0.005, -0.005, 32.091, -57.299]) {
    await assertFails(db.ref('sightings/bad').set(post('a', { lat, audioUrl: null })));
  }
});

test('others read a post, cannot change it, and do not see hidden ones', async () => {
  await save({ 'sightings/s1': post('a'), 'sightings/s2': hiddenPost('a') });
  const other = anonymous('b').database();
  await assertSucceeds(other.ref('sightings/s1').once('value'));
  await assertFails(other.ref('sightings/s2').once('value'));
  // Any other way to list the posts would show the hidden ones too.
  const list = other.ref('sightings');
  await assertFails(list.once('value'));
  await assertFails(list.limitToLast(300).once('value'));
  await assertFails(list.orderByChild('shownAt').once('value'));
  await assertFails(list.orderByChild('shownAt').endAt(5).once('value'));
  await assertFails(list.orderByChild('shownAt').equalTo(null).once('value'));
  await assertFails(list.orderByChild('timestamp').startAt(1).once('value'));
  await assertFails(everyone(env.unauthenticatedContext().database()).once('value'));
  const visible = await assertSucceeds(everyone(other).once('value'));
  assert.deepStrictEqual(Object.keys(visible.val()), ['s1']);
  const fromFalse = await list.orderByChild('shownAt').startAt(false).once('value');
  assert.deepStrictEqual(Object.keys(fromFalse.val()), ['s1']);

  await assertFails(other.ref('sightings/s1/reportCount').set(1));
  await assertFails(other.ref('sightings/s1/nameEn').set('Changed'));
  await assertFails(other.ref('sightings/s1').remove());
  await assertFails(account('a').database().ref('sightings/s1/nameEn').set('Changed'));
  await assertFails(account('a').database().ref('sightings/s2')
    .update({ hidden: false, shownAt: 5 }));
  await assertSucceeds(account('a').database().ref('sightings/s1').remove());
});

const report = (context, uid, change, changes = {}) => {
  const all = {
    [`reports/s1_${uid}`]:
      { sightingId: 's1', userId: uid, reason: 'wrong', createdAt: Date.now(), ...changes },
  };
  for (const [key, value] of Object.entries(change)) {
    all[`sightings/s1/${key}`] = value;
  }
  return context.database().ref().update(all);
};

test('each user reports a post once, as themselves', async () => {
  await save({ 'sightings/s1': post('a') });
  const count = { reportCount: 1 };
  await assertFails(report(account('b'), 'b', count, { createdAt: 'x' }));
  await assertFails(report(account('b'), 'b', count, { reason: 'x' }));
  await assertFails(report(account('b'), 'b', count, { userId: 'c' }));
  await assertFails(report(account('b'), 'c', count));
  await assertFails(report(account('b'), 'b', {})); // It must be counted.
  await assertSucceeds(report(account('b'), 'b', count));
  await assertFails(report(account('b'), 'b', { reportCount: 2 }));
});

test('three reports hide a post, and nobody can cheat with the count', async () => {
  await save({ 'sightings/s1': post('a') });
  const b = account('b');
  await assertFails(b.database().ref('sightings/s1').update({ reportCount: 1 }));
  await assertFails(b.database().ref('sightings/s1').update({ hidden: true, shownAt: null }));
  await assertFails(b.database().ref('sightings/s1/shownAt').remove());
  await assertFails(report(anonymous('b'), 'b', { reportCount: 1 }));
  await assertFails(report(b, 'b', { reportCount: 3, hidden: true, shownAt: null }));
  await assertFails(report(b, 'b', { reportCount: 1, hidden: true, shownAt: null }));
  await assertFails(report(b, 'b', { reportCount: 1, shownAt: null }));
  await assertFails(report(b, 'b', { reportCount: 1, nameEn: 'Changed' }));
  await assertSucceeds(report(b, 'b', { reportCount: 1 }));
  // Somebody who counted before "b" did must count again.
  await assertFails(report(account('c'), 'c', { reportCount: 1 }));
  await assertSucceeds(report(account('c'), 'c', { reportCount: 2 }));
  await assertFails(report(account('d'), 'd', { reportCount: 3 }));
  await assertFails(report(account('d'), 'd', { reportCount: 3, hidden: true }));
  await assertSucceeds(report(account('d'), 'd', { reportCount: 3, hidden: true, shownAt: null }));
  await assertFails(b.database().ref('sightings/s1').once('value'));
  assert.strictEqual((await everyone(b.database()).once('value')).val(), null);
  await assertSucceeds(account('a').database().ref('sightings/s1').once('value'));
});

test('without a Google account a report is kept, but does not count', async () => {
  await save({ 'sightings/s1': post('a'), 'sightings/s2': hiddenPost('a') });
  const guest = anonymous('b');
  await assertFails(report(guest, 'b', { reportCount: 1 }));
  await assertFails(report(guest, 'b', { hidden: true, shownAt: null }));
  await assertFails(report(guest, 'c', {}));
  await assertSucceeds(report(guest, 'b', {}, { reason: 'user' }));
  await assertFails(report(guest, 'b', {}));
  await assertFails(guest.database().ref('reports/s2_b')
    .set({ sightingId: 's2', userId: 'b', reason: 'user', createdAt: 1 }));
  await assertFails(guest.database().ref('reports/none_b')
    .set({ sightingId: 'none', userId: 'b', reason: 'user', createdAt: 1 }));
  await assertSucceeds(report(account('c'), 'c', { reportCount: 1 }, { reason: 'user' }));
});

test('a user can find and delete everything they shared, without the functions', async () => {
  await save({ 'sightings/s1': post('a'), 'sightings/s2': hiddenPost('a'),
    'sightings/s3': post('c'), 'users/a': { alertRadiusKm: 10 } });
  const postsOfA = (uid) => account(uid).database().ref('sightings').orderByChild('userId')
    .equalTo('a').once('value');
  await assertFails(postsOfA('b'));
  const posts = (await assertSucceeds(postsOfA('a'))).val();
  assert.deepStrictEqual(Object.keys(posts).sort(), ['s1', 's2']);
  for (const id of Object.keys(posts)) {
    await assertSucceeds(account('a').database().ref(`sightings/${id}`).remove());
  }
  await assertSucceeds(account('a').database().ref('users/a').remove());
});

test('a user profile is private', async () => {
  const mine = account('a').database().ref('users/a');
  await assertSucceeds(mine.update({ alertsOn: true, alertRadiusKm: 10, fcmToken: 't',
    lat: 32.1, lng: 34.8, geohash: 'sv8wrqfm2p' }));
  await assertSucceeds(mine.update({ alertsOn: false, lat: null, lng: null, geohash: null,
    fcmToken: null }));
  for (const change of [{ alertRadiusKm: 500 }, { lat: 'x' }, { fcmToken: 5 }, { alertsOn: 'yes' },
    { extra: 1 }]) {
    await assertFails(mine.update(change));
  }
  await assertFails(account('b').database().ref('users/a').once('value'));
  await assertFails(account('b').database().ref('users').once('value'));
  await assertFails(account('b').database().ref('reports').once('value'));
});

test('files go only into the owner folder, with the right type', async () => {
  const upload = (context, name, type) =>
    uploadBytes(ref(context.storage(), name), new Uint8Array([1, 2, 3]), { contentType: type });
  await assertSucceeds(upload(account('a'), 'media/a/s1.wav', 'audio/wav'));
  await assertFails(upload(account('a'), 'media/b/s1.wav', 'audio/wav'));
  await assertFails(upload(account('a'), 'media/a/s1.exe', 'audio/wav'));
  await assertFails(upload(anonymous('c'), 'media/c/s1.wav', 'audio/wav'));
});
