// The rules of the game: Game.java, Explore.java, Badge.java and LocalBirds.java of the Android app.
// The numbers come from there too (generated/shared.js). Keep the two in step.
import shared from './generated/shared.js';
import { distanceKm } from './sighting.js';

const DAY = 24 * 60 * 60 * 1000;
const { points: POINTS, levelStep, stageLevels, tasks: TASKS, thirdTasks } = shared.game;
export { POINTS };

/** Game.pointsFor: how many points a level needs, from the beginning. */
export const pointsFor = (level) => levelStep * level * (level - 1);

/** The number of the day since 1970, by the clock of this iPhone. */
export const dayOf = (time) =>
  Math.floor((time - new Date(time).getTimezoneOffset() * 60_000) / DAY);

/** Game.tasksOf: the numbers of the day's goals in the list "goals" of the texts. */
export const tasksOf = (day) => [0, 1, thirdTasks[day % thirdTasks.length]];

/** Game.Place: a square of about one kilometre. */
export const placeOf = (lat, lng) => `${Math.round(lat * 100)},${Math.round(lng * 100)}`;

/** The south-west and the north-east corner of a square, as Leaflet wants them. */
export const cornersOf = (place) => {
  const [lat, lng] = place.split(',').map(Number);
  return [[(lat - 0.5) / 100, (lng - 0.5) / 100], [(lat + 0.5) / 100, (lng + 0.5) / 100]];
};

const newDay = (date) => ({ date, kinds: new Set(), known: new Set(), heard: new Set(),
  newKinds: 0, newPlaces: 0 });

function goalsOf(day) {
  const have = { ONE_BIRD: day.kinds.size, THREE_KINDS: day.kinds.size, NEW_PLACE: day.newPlaces,
    KNOWN_KIND: day.known.size, TWO_BY_SOUND: day.heard.size, NEW_KIND: day.newKinds };
  return tasksOf(day.date).map((index) => {
    const { name, need } = TASKS[index];
    return { index, name, need, have: Math.min(have[name], need), done: have[name] >= need };
  });
}

/** Game.play: everything is worked out again from the saved birds every time. */
export function play(finds, today) {
  let points = 0;
  let days = 0;
  let day = null;
  const kinds = new Set();
  const places = new Set();
  let goals = goalsOf(newDay(today));
  const goalPoints = () => (day ? POINTS.goal * goalsOf(day).filter((goal) => goal.done).length : 0);
  for (const find of [...finds].sort((a, b) => a.timestamp - b.timestamp)) {
    const date = dayOf(find.timestamp);
    if (day?.date !== date) {
      points += goalPoints();
      day = newDay(date);
      days++;
    }
    const code = find.speciesCode;
    const firstToday = !day.kinds.has(code);
    day.kinds.add(code);
    if (!kinds.has(code)) {
      kinds.add(code);
      points += POINTS.newKind;
      day.newKinds++;
    } else if (firstToday) {
      points += POINTS.seenAgain;
      day.known.add(code);
    }
    if (find.source === 'SOUND') {
      day.heard.add(code);
    }
    if (find.lat != null && find.lng != null && !places.has(placeOf(find.lat, find.lng))) {
      places.add(placeOf(find.lat, find.lng));
      points += POINTS.newPlace;
      day.newPlaces++;
    }
    if (date === today) {
      goals = goalsOf(day);
    }
  }
  points += goalPoints();
  let level = 1;
  while (points >= pointsFor(level + 1)) {
    level++;
  }
  const start = pointsFor(level);
  const next = pointsFor(level + 1);
  return { points, kinds, places, days, goals, level,
    stage: stageLevels.filter((from) => level >= from).length - 1,
    toNextLevel: next - points, percent: Math.floor((points - start) * 100 / (next - start)),
    goalsDone: goals.filter((goal) => goal.done).length };
}

/** Badge.have: how many the user has of what the badge counts, never more than needed. */
export const badgeHave = ({ of, need }, state) =>
  Math.min(need, { KINDS: state.kinds.size, PLACES: state.places.size, DAYS: state.days }[of]);

export const isEarned = (badge, state) => badgeHave(badge, state) === badge.need;

/** Game.reward: what one more bird brought. @param before all birds without `added` */
export function reward(before, added) {
  const day = dayOf(added.timestamp);
  const old = play(before, day);
  const after = play([...before, added], day);
  return { points: after.points - old.points, isNewKind: after.kinds.size > old.kinds.size,
    isNewPlace: after.places.size > old.places.size, isNewLevel: after.level > old.level,
    goals: after.goals.filter((goal, i) => goal.done && !old.goals[i].done),
    badges: shared.badges.filter((badge) => isEarned(badge, after) && !isEarned(badge, old)), after };
}

/**
 * Explore.find: what other people heard around here in the last days. Birds that people disturb or
 * take are never in it: a game must not send anybody to look for them.
 */
export function explore(others, mine, here, now) {
  const newest = new Map();
  for (const s of others) {
    if (s.lat == null || s.lng == null || s.hidden || shared.sensitive.includes(s.speciesCode)
        || s.timestamp < now - shared.game.exploreDays * DAY) {
      continue;
    }
    if (!(newest.get(s.speciesCode)?.timestamp >= s.timestamp)) {
      newest.set(s.speciesCode, s);
    }
  }
  return [...newest.values()]
    .map((s) => ({ sighting: s, km: distanceKm(here, s), isNew: !mine.has(s.speciesCode) }))
    .sort((a, b) => b.isNew - a.isNew || a.km - b.km
      || (a.sighting.speciesCode < b.sighting.speciesCode ? -1 : 1))
    .slice(0, shared.game.exploreMost);
}

/** Explore.pinPlace: spreads the birds of one square a little, so that all can be seen. */
export function pinPlace({ speciesCode, lat, lng }) {
  let code = 0;
  for (const letter of speciesCode) {
    code = (code * 31 + letter.charCodeAt(0)) % 10007;
  }
  return [lat + (code % 7 - 3) * shared.game.exploreSpread,
    lng + (Math.floor(code / 7) % 7 - 3) * shared.game.exploreSpread];
}

/** LocalBirds.pick: the common birds of an area. @param chances a number per line of species.txt */
export const localBirds = (lines, chances) => lines
  .map((bird, i) => ({ bird, chance: chances[i] }))
  .filter(({ bird, chance }) => bird && chance >= shared.game.common
    && !shared.sensitive.includes(bird.code))
  .sort((a, b) => b.chance - a.chance)
  .map(({ bird }) => bird);
