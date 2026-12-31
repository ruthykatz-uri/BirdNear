// The game on the iPhone page must count like the Android app: GameTest.java and ExploreTest.java
// check the same things there.
process.env.TZ = 'UTC';
const test = require('node:test');
const assert = require('node:assert');
const path = require('node:path');
const { pathToFileURL } = require('node:url');

const load = (name) => import(pathToFileURL(path.join(__dirname, '..', 'web', name)));
const DAY_MS = 24 * 60 * 60 * 1000;
/** Day 20000 since 1970 divides by 4, so its third goal is a new place. */
const DAY = 20_000;
const find = (speciesCode, day, lat = null, lng = null, source = 'SOUND') =>
  ({ speciesCode, timestamp: (DAY + day) * DAY_MS + 1000, lat, lng, source });
const names = (goals) => goals.map((goal) => goal.name);

test('the game counts points, places, goals and levels', async () => {
  const { play, reward, pointsFor, tasksOf, cornersOf } = await load('game.js');
  const start = play([], DAY);
  assert.deepStrictEqual([start.points, start.level, start.stage, start.toNextLevel, start.percent,
    start.goals.length, start.goalsDone], [0, 1, 0, 100, 0, 3, 0]);

  const hoopoe = find('hoopoe', 0, 32.1, 34.8);
  const first = reward([], hoopoe);
  assert.strictEqual(first.points, 100 + 30 + 20 + 20);
  assert.deepStrictEqual([first.isNewKind, first.isNewPlace, first.isNewLevel], [true, true, true]);
  assert.deepStrictEqual(names(first.goals), ['ONE_BIRD', 'NEW_PLACE']);
  assert.deepStrictEqual([first.after.level, first.after.stage], [2, 1]);
  const badges = (won) => won.badges.map(({ of, need }) => `${of} ${need}`);
  assert.deepStrictEqual(badges(first), ['KINDS 1']);

  const again = reward([hoopoe], find('hoopoe', 0, 32.1, 34.8));
  assert.deepStrictEqual([again.points, again.isNewKind, again.goals.length, again.badges.length],
    [0, false, 0, 0]);

  // Only the badge: the kind is known, the goals are done, and the level stays.
  const second = find('hoopoe', 0, 32.2, 34.8);
  const third = find('hoopoe', 0, 32.3, 34.8);
  assert.deepStrictEqual(badges(reward([hoopoe], second)), []);
  const badge = reward([hoopoe, second], third);
  assert.deepStrictEqual([badges(badge), badge.points, badge.isNewLevel, badge.goals.length],
    [['PLACES 3'], 30, false, 0]);
  assert.deepStrictEqual(badges(reward([hoopoe, second, third], find('hoopoe', 0, 32.4, 34.8))), []);
  assert.deepStrictEqual(badges(reward([hoopoe, find('hoopoe', 1, 32.2, 34.8)],
    find('hoopoe', 2, 32.3, 34.8))), ['PLACES 3', 'DAYS 3']);

  const next = reward([find('hoopoe', 0)], find('hoopoe', 1));
  assert.strictEqual(next.points, 10 + 20 + 20);
  assert.deepStrictEqual(names(next.goals), ['ONE_BIRD', 'KNOWN_KIND']);
  assert.strictEqual(next.after.days, 2);

  const places = play([find('hoopoe', 0, 32.101, 34.801), find('hoopoe', 0, 32.099, 34.799),
    find('hoopoe', 0, 32.12, 34.8)], DAY).places;
  assert.strictEqual(places.size, 2);
  assert.deepStrictEqual(cornersOf([...places][0]).flat().map((x) => x.toFixed(3)),
    ['32.095', '34.795', '32.105', '34.805']);

  const [, , byEar] = play([find('hoopoe', 2), find('great tit', 2, null, null, 'PHOTO')], DAY + 2).goals;
  assert.deepStrictEqual([byEar.name, byEar.have, byEar.done], ['TWO_BY_SOUND', 1, false]);

  assert.strictEqual(play([find('hoopoe', 0)], DAY + 1).goalsDone, 0);
  assert.deepStrictEqual([3, 4].map((day) => tasksOf(DAY + day)[2]), [5, 2]);
  assert.deepStrictEqual([1, 2, 3, 4, 14].map(pointsFor), [0, 100, 300, 600, 9100]);
  const two = [hoopoe, find('hoopoe', 1, 32.1, 34.8)];
  assert.strictEqual(play(two, DAY).points, play([...two].reverse(), DAY).points);
});

test('the badges of the game count kinds, places and days', async () => {
  const { play, badgeHave } = await load('game.js');
  const shared = (await load('generated/shared.js')).default;
  const state = play(Array.from({ length: 5 }, (_, i) => find(`bird${i}`, i, 32 + i / 10, 34.8)), DAY);
  assert.deepStrictEqual(shared.badges.map(({ of, need }) => `${of} ${need}`), ['KINDS 1', 'KINDS 5',
    'KINDS 10', 'KINDS 25', 'KINDS 50', 'KINDS 100', 'PLACES 3', 'PLACES 10', 'PLACES 25',
    'DAYS 3', 'DAYS 10', 'DAYS 30']);
  assert.deepStrictEqual(shared.badges.map((badge) => badgeHave(badge, state)),
    [1, 5, 5, 5, 5, 5, 3, 5, 5, 3, 5, 5]);
});

test('the map of the game shows each kind once, new ones first, and never one that people disturb', async () => {
  const { explore, pinPlace } = await load('game.js');
  const now = 1_800_000_000_000;
  const here = { lat: 32.1, lng: 34.8 };
  const bird = (speciesCode, lat, timestamp = now) => ({ speciesCode, lat, lng: 34.8, timestamp });
  const codes = (list, mine = []) =>
    explore(list, new Set(mine), here, now).map((b) => b.sighting.speciesCode);
  assert.deepStrictEqual(codes([bird('known', 32.1), bird('far', 32.2), bird('close', 32.11)], ['known']),
    ['close', 'far', 'known']);
  const tits = explore([bird('tit', 32.1, now - DAY_MS), bird('tit', 32.2),
    bird('tit', 32.3, now - 2 * DAY_MS)], new Set(), here, now);
  assert.deepStrictEqual(tits.map((b) => b.sighting.lat), [32.2]);
  assert.deepStrictEqual(codes([{ ...bird('hidden', 32.1), hidden: true }, bird('nowhere', null),
    bird('old', 32.1, now - 8 * DAY_MS), bird('eueowl1', 32.1)]), []);
  assert.strictEqual(codes(Array.from({ length: 50 }, (_, i) => bird(`bird${i}`, 32.1))).length, 30);
  for (const code of ['hoopoe', 'gretit1', 'houspa', 'a', 'zzzzzz9']) {
    const [lat, lng] = pinPlace(bird(code, 32.1));
    assert.ok(Math.abs(lat - 32.1) < 0.0031 && Math.abs(lng - 34.8) < 0.0031);
  }
});

test('the birds to look for are the common ones, without those that people disturb', async () => {
  const { localBirds } = await load('game.js');
  const lines = [null, ...['eurrob1', 'hoopoe', 'perfal', 'houspa'].map((code) => ({ code }))];
  assert.deepStrictEqual(localBirds(lines, [1, 0.05, 0.5, 0.8, 0.9]).map((b) => b.code),
    ['houspa', 'hoopoe']);
});

test('every text of the game is there in both languages', async () => {
  const strings = (await load('generated/strings.js')).default;
  assert.deepStrictEqual(Object.keys(strings.en)
    .filter((key) => key !== 'app_name' && !(key in strings.he)), []);
  for (const language of ['en', 'he']) {
    assert.deepStrictEqual([strings[language].stages.length, strings[language].goals.length], [5, 6]);
  }
});
