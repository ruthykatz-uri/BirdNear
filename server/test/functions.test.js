// Needs the functions emulator too: checks that reports really hide a post.
const test = require('node:test');
const assert = require('node:assert');
const { initializeTestEnvironment } = require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc } = require('firebase/firestore');

test('three reports hide a post', async () => {
  const env = await initializeTestEnvironment({ projectId: 'demo-birdnear' });
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, 'sightings/r1'), { userId: 'a', reportCount: 0, hidden: false });
    const current = async () => (await getDoc(doc(db, 'sightings/r1'))).data();
    const waitFor = async (count) => {
      for (let i = 0; i < 100 && (await current()).reportCount < count; i++) {
        await new Promise((done) => setTimeout(done, 200));
      }
      return current();
    };
    for (const [count, user] of ['b', 'c', 'd'].entries()) {
      await setDoc(doc(db, `reports/r1_${user}`), { sightingId: 'r1', userId: user });
      const sighting = await waitFor(count + 1);
      assert.strictEqual(sighting.reportCount, count + 1);
      assert.strictEqual(sighting.hidden, count + 1 >= 3);
    }
  });
  await env.cleanup();
});
