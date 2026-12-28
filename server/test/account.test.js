// Needs all the emulators: checks that deleting an account removes everything of that user only.
const test = require('node:test');
const assert = require('node:assert');
const { initializeTestEnvironment } = require('@firebase/rules-unit-testing');
const { initializeApp, deleteApp } = require('firebase/app');
const { getAuth, connectAuthEmulator, signInAnonymously } = require('firebase/auth');
const { getFunctions, connectFunctionsEmulator, httpsCallable } = require('firebase/functions');
const { doc, getDoc, setDoc } = require('firebase/firestore');
const { ref, uploadBytes, getMetadata } = require('firebase/storage');

test('deleting an account removes what that user posted', async () => {
  const env = await initializeTestEnvironment({ projectId: 'demo-birdnear' });
  const app = initializeApp({
    projectId: 'demo-birdnear', apiKey: 'demo', storageBucket: 'demo-birdnear.appspot.com',
  });
  const auth = getAuth(app);
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true });
  const functions = getFunctions(app);
  connectFunctionsEmulator(functions, '127.0.0.1', 5001);
  const { user } = await signInAnonymously(auth);
  const mine = `media/${user.uid}/x.jpg`;

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, 'sightings/mine'), { userId: user.uid });
    await setDoc(doc(db, 'sightings/theirs'), { userId: 'someone' });
    await setDoc(doc(db, `users/${user.uid}`), { displayName: 'A' });
    await setDoc(doc(db, `users/${user.uid}/blocked/b`), {});
    await uploadBytes(ref(context.storage('gs://demo-birdnear.appspot.com'), mine),
      new Uint8Array([1]), { contentType: 'image/jpeg' });
  });

  const answer = await httpsCallable(functions, 'deleteAccount')();
  assert.strictEqual(answer.data.deleted, true);

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const exists = async (path) => (await getDoc(doc(db, path))).exists();
    assert.strictEqual(await exists('sightings/mine'), false);
    assert.strictEqual(await exists('sightings/theirs'), true);
    assert.strictEqual(await exists(`users/${user.uid}`), false);
    assert.strictEqual(await exists(`users/${user.uid}/blocked/b`), false);
    await assert.rejects(getMetadata(
      ref(context.storage('gs://demo-birdnear.appspot.com'), mine)));
  });
  await deleteApp(app);
  await env.cleanup();
});
