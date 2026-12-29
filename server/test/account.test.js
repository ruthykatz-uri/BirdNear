// Needs all the emulators: checks that deleting an account removes everything of that user only.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment } = require('@firebase/rules-unit-testing');
const { initializeApp, deleteApp } = require('firebase/app');
const { getAuth, connectAuthEmulator, signInAnonymously } = require('firebase/auth');
const { getFunctions, connectFunctionsEmulator, httpsCallable } = require('firebase/functions');
const { ref, uploadBytes, getMetadata } = require('firebase/storage');

test('deleting an account removes what that user posted', async () => {
  const env = await initializeTestEnvironment({
    projectId: 'demo-birdnear',
    database: { rules: fs.readFileSync(path.join(__dirname, '..', 'database.rules.json'), 'utf8') },
  });
  const app = initializeApp({
    projectId: 'demo-birdnear', apiKey: 'demo', storageBucket: 'demo-birdnear.appspot.com',
  });
  const auth = getAuth(app);
  connectAuthEmulator(auth, `http://${process.env.FIREBASE_AUTH_EMULATOR_HOST ?? '127.0.0.1:9099'}`, { disableWarnings: true });
  const functions = getFunctions(app);
  connectFunctionsEmulator(functions, '127.0.0.1', 5001);
  const { user } = await signInAnonymously(auth);
  const mine = `media/${user.uid}/x.jpg`;

  await env.withSecurityRulesDisabled(async (context) => {
    await context.database().ref().set({
      sightings: { mine: { userId: user.uid }, theirs: { userId: 'someone' } },
      reports: { [`theirs_${user.uid}`]: { sightingId: 'theirs', userId: user.uid } },
      users: { [user.uid]: { alertsOn: true }, someone: { alertsOn: true } },
    });
    await uploadBytes(ref(context.storage('gs://demo-birdnear.appspot.com'), mine),
      new Uint8Array([1]), { contentType: 'image/jpeg' });
  });

  const answer = await httpsCallable(functions, 'deleteAccount')();
  assert.strictEqual(answer.data.deleted, true);

  await env.withSecurityRulesDisabled(async (context) => {
    const left = (await context.database().ref().once('value')).val();
    assert.deepStrictEqual(left,
      { sightings: { theirs: { userId: 'someone' } }, users: { someone: { alertsOn: true } } });
    await assert.rejects(getMetadata(
      ref(context.storage('gs://demo-birdnear.appspot.com'), mine)));
  });
  await deleteApp(app);
  await env.cleanup();
});
