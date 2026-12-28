const test = require('node:test');
const assert = require('node:assert');
const logic = require('../functions/logic');

const sighting = { userId: 'a', speciesCode: 'hoopoe', lat: 32.1, lng: 34.8, hidden: false };
const near = { uid: 'b', alertsOn: true, fcmToken: 't', lat: 32.12, lng: 34.8, alertRadiusKm: 5 };

test('only close users who asked for alerts hear about a sighting', () => {
  const users = [
    near,
    { ...near, uid: 'a' }, // the one who saw it
    { ...near, uid: 'off', alertsOn: false },
    { ...near, uid: 'far', lat: 32.3 },
    { ...near, uid: 'other', alertSpecies: ['eurrob1'] },
  ];
  assert.deepStrictEqual(logic.usersToAlert(sighting, users).map((u) => u.uid), ['b']);
  assert.deepStrictEqual(logic.usersToAlert({ ...sighting, hidden: true }, users), []);
});

test('private eBird places are left out', () => {
  const answer = logic.fromEbird([
    { speciesCode: 'hoopoe', lat: 1, lng: 2, locationPrivate: false, comName: 'Hoopoe' },
    { speciesCode: 'hoopoe', lat: 1, lng: 2, locationPrivate: true },
  ]);
  assert.strictEqual(answer.length, 1);
  assert.strictEqual(answer[0].nameEn, 'Hoopoe');
});

test('the answer of the online AI is read carefully', () => {
  const text = 'Sure!\n```json\n{"guesses":[{"scientificName":"Upupa epops","confidence":7}]}\n```';
  assert.deepStrictEqual(logic.readGuesses(text),
    [{ scientificName: 'Upupa epops', confidence: 1 }]);
  assert.deepStrictEqual(logic.readGuesses('no idea'), []);
  assert.deepStrictEqual(logic.readGuesses('{broken'), []);
});
