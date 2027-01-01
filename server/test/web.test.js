// Runs against the Firebase emulators: a sighting built by the iPhone web page must pass the rules.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const { initializeTestEnvironment, assertSucceeds } = require('@firebase/rules-unit-testing');

test('the rules accept what the iPhone web page posts', async () => {
  const web = await import(pathToFileURL(path.join(__dirname, '..', 'web', 'sighting.js')));
  assert.strictEqual(web.geohash(57.64911, 10.40744, 9), 'u4pruydqq');
  const env = await initializeTestEnvironment({
    projectId: 'demo-birdnear',
    database: { rules: fs.readFileSync(path.join(__dirname, '..', 'database.rules.json'), 'utf8') },
  });
  await env.clearDatabase();
  const db = env.authenticatedContext('a', { firebase: { sign_in_provider: 'google.com' } })
    .database();
  const user = { uid: 'a', name: 'Dana Test' };
  const place = { lat: 32.087654, lng: 34.789123 };
  // A common bird, and a sensitive one whose place is blurred more.
  for (const code of ['lesred1', 'goleag']) {
    const bird = { code, scientific: 'Avis test', en: 'Test bird', he: '' };
    await assertSucceeds(db.ref(`sightings/${code}`).set(
      web.buildSighting(bird, place, user, Date.now())));
  }
  // Heard by the iPhone when its place was not known.
  const bird = { code: 'lesred1', scientific: 'Avis test', en: 'Test bird', he: '' };
  await assertSucceeds(db.ref('sightings/no-place').set(
    web.buildSighting(bird, null, user, Date.now(), { confidence: 0.7, source: 'SOUND' })));
  // Somebody who never signed in: no name.
  const guest = env.authenticatedContext('g', { firebase: { sign_in_provider: 'anonymous' } })
    .database();
  await assertSucceeds(guest.ref('sightings/guest').set(
    web.buildSighting(bird, place, { uid: 'g', name: null, anonymous: true }, Date.now())));
  await env.cleanup();
});

test('the iPhone page shows its own bird names, not what the author wrote', async () => {
  const { useOwnNames } = await import(
    pathToFileURL(path.join(__dirname, '..', 'web', 'core.js')));
  const byCode = new Map([['hoopoe', { code: 'hoopoe', scientific: 'Upupa epops',
    en: 'Eurasian Hoopoe', he: 'דוכיפת' }]]);
  const post = { speciesCode: 'hoopoe', scientificName: 'x', nameEn: 'Something rude', userId: 'a' };
  assert.deepStrictEqual(useOwnNames([post, { ...post, speciesCode: 'madeup' }], byCode),
    [{ speciesCode: 'hoopoe', scientificName: 'Upupa epops', nameEn: 'Eurasian Hoopoe',
      nameHe: 'דוכיפת', userId: 'a' }]);
});

test('a followed bird gets the Hebrew name that was learned later', async () => {
  const { followedBirds } = await import(
    pathToFileURL(path.join(__dirname, '..', 'web', 'core.js')));
  const byCode = new Map([
    ['bkcchi', { code: 'bkcchi', en: 'Black-capped Chickadee', he: '' }],
    ['hoopoe', { code: 'hoopoe', en: 'Eurasian Hoopoe', he: 'דוכיפת' }],
    ['blujay', { code: 'blujay', en: 'Blue Jay', he: '' }]]);
  const alerts = ['bkcchi', 'hoopoe', 'blujay'].map((speciesCode) => ({ speciesCode }));
  const names = (pages) => [...followedBirds(alerts, byCode, pages).values()].map((b) => b.he);
  assert.deepStrictEqual(names([]), ['', 'דוכיפת', '']);
  assert.deepStrictEqual(names([{ code: 'bkcchi', nameHe: 'ירגזי שחור-כיפה' },
    { code: 'hoopoe', nameHe: 'אחר' }]), ['ירגזי שחור-כיפה', 'דוכיפת', '']);
  assert.strictEqual(byCode.get('bkcchi').he, ''); // The list itself stays as it is.
});

test('the Alerts tab of the iPhone page shows what others shared', async () => {
  const { fromOthers } = await import(
    pathToFileURL(path.join(__dirname, '..', 'web', 'core.js')));
  const post = (id, userId, lat, lng) => ({ id, userId, lat, lng, timestamp: 1 });
  const all = [post('mine', 'me', 32.08, 34.78), post('close', 'dana', 32.10, 34.80),
    post('haifa', 'noam', 32.79, 34.99), post('no-place', 'dana', null, null),
    post('reported', 'noam', 32.08, 34.78), post('blocked', 'rude', 32.08, 34.78)];
  const filter = { reported: ['reported'], blocked: ['rude'], radiusKm: 10 };
  const ids = (list) => list.map((s) => s.id);
  assert.deepStrictEqual(ids(fromOthers(all, 'me', filter)), ['close', 'haifa', 'no-place']);
  assert.deepStrictEqual(ids(fromOthers(all, 'me',
    { ...filter, near: { lat: 32.08, lng: 34.78 } })), ['close']);
});

test('the iPhone page knows hunters and usual routes like the Android app', async () => {
  const { readFacts, north, south, stopIn, direction } = await import(
    pathToFileURL(path.join(__dirname, '..', 'web', 'core.js')));
  const strings = (await import(
    pathToFileURL(path.join(__dirname, '..', 'web', 'generated', 'strings.js')))).default;
  const lines = (name) => fs.readFileSync(path.join(__dirname, '..', 'web', name), 'utf8');
  const find = (code, place) => readFacts(...['facts.txt', 'routes.txt'].map((name) =>
    lines(name).split('\n').find((line) => line.startsWith(`${code}|`))), place);
  const telAviv = { lat: 32.08, lng: 34.78 };
  const newYork = { lat: 40.71, lng: -74.01 };

  assert.strictEqual(find('goleag').kind, 'P');
  assert.strictEqual(find('houspa').kind, 'N');
  const stork = find('whisto1', telAviv);
  assert.strictEqual(strings.en.regions[north(stork).region], 'Eastern Europe');
  assert.strictEqual(strings.en.regions[south(stork).region], 'East Africa');
  assert.deepStrictEqual([north(stork).month, south(stork).month], [7, 1]);
  assert.deepStrictEqual([1, 4, 9].map((month) => direction(stork, month)), [0, 1, -1]);
  // The same bird has another route in America.
  assert.ok(north(find('barswa', telAviv)).lng > 0);
  assert.ok(north(find('barswa', newYork)).lng < -60);
  // What is not known is not shown.
  assert.deepStrictEqual(find('hoopoe', telAviv).route, []);
  assert.strictEqual(find('rufhum').travel, 0);
  // Gaps, and the edge of the map: 170 is close to -170.
  const far = readFacts('x|N|1|2', 'x|0:?|150:1,170,3;;;;;;9,175,4;;;;;', { lat: 0, lng: -170 });
  assert.strictEqual(far.route.length, 12);
  assert.strictEqual(stopIn(far, 12), null);
  assert.deepStrictEqual([north(far).month, south(far).month], [7, 1]);
  for (const language of ['en', 'he']) {
    assert.deepStrictEqual([strings[language].foods.length, strings[language].regions.length], [10, 23]);
  }
});
