// Runs against the Firebase emulators: a sighting built by the iPhone web page must pass the rules.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const { initializeTestEnvironment, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc } = require('firebase/firestore');

test('the rules accept what the iPhone web page posts', async () => {
  const web = await import(pathToFileURL(path.join(__dirname, '..', 'web', 'sighting.js')));
  assert.strictEqual(web.geohash(57.64911, 10.40744, 9), 'u4pruydqq');
  const env = await initializeTestEnvironment({
    projectId: 'demo-birdnear',
    firestore: { rules: fs.readFileSync(path.join(__dirname, '..', 'firestore.rules'), 'utf8') },
  });
  const db = env.authenticatedContext('a', { firebase: { sign_in_provider: 'google.com' } })
    .firestore();
  const user = { uid: 'a', name: 'Dana Test' };
  const place = { lat: 32.087654, lng: 34.789123 };
  // A common bird, and a sensitive one whose place is blurred more.
  for (const code of ['lesred1', 'goleag']) {
    const bird = { code, scientific: 'Avis test', en: 'Test bird', he: '' };
    await assertSucceeds(setDoc(doc(db, `sightings/${code}`),
      web.buildSighting(bird, place, user, Date.now())));
  }
  // Heard by the iPhone when its place was not known.
  const bird = { code: 'lesred1', scientific: 'Avis test', en: 'Test bird', he: '' };
  await assertSucceeds(setDoc(doc(db, 'sightings/no-place'),
    web.buildSighting(bird, null, user, Date.now(), { confidence: 0.7, source: 'SOUND' })));
  await env.cleanup();
});
