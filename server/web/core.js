// The rules of the Android app that need no screen. Each function names the Java it follows.
import shared from './generated/shared.js';
import { distanceKm } from './sighting.js';

export const HOUR = 60 * 60 * 1000;
export const DAY = 24 * HOUR;

/** LocationFilter.week: BirdNET's year has 48 weeks. */
export function week(date) {
  const weekOfMonth = Math.min(4, Math.floor((date.getDate() - 1) / 7) + 1);
  return date.getMonth() * 4 + weekOfMonth;
}

/** ImageClassifier.scoresBySpecies */
export function scoresBySpecies(output, photoLines, count) {
  const scores = new Float32Array(count);
  output.forEach((value, i) => {
    const line = photoLines[i];
    if (line >= 0) {
      scores[line] = Math.min(1, scores[line] + value / 256);
    }
  });
  return scores;
}

/** GuessCollector: each bird keeps its best score while the app listens. */
export class GuessCollector {
  constructor(lines) {
    this.lines = lines;
    this.scores = new Float32Array(lines.length);
    this.sounds = new Array(lines.length);
  }

  add(scores, sound) {
    for (let i = 0; i < scores.length; i++) {
      if (scores[i] > this.scores[i]) {
        this.scores[i] = scores[i];
        this.sounds[i] = sound;
      }
    }
  }

  best(count, weights) {
    const guesses = [];
    for (let i = 0; i < this.scores.length; i++) {
      const confidence = weights ? this.scores[i] * weights[i] : this.scores[i];
      if (confidence >= shared.weakestGuess && this.lines[i]) {
        guesses.push({ bird: this.lines[i], confidence, sound: this.sounds[i] });
      }
    }
    return guesses.sort((a, b) => b.confidence - a.confidence).slice(0, count);
  }
}

/** SharedFilter.matches */
export function matches(wanted, ...names) {
  return !wanted || names.some((name) => name && name.toLowerCase().includes(wanted));
}

/** SharedFilter.withoutReported and SharedFilter.apply */
export function filterShared(all, { reported, blocked, since = 0, near = null, radiusKm, search = '' }) {
  const wanted = search.trim().toLowerCase();
  return all.filter((s) => !reported.includes(s.id) && !blocked.includes(s.userId)
    && s.timestamp >= since
    && (!near || (s.lat != null && distanceKm(near, s) <= radiusKm))
    && matches(wanted, s.nameEn, s.nameHe, s.scientificName));
}

/**
 * SharedSightings.useOwnNames: anybody can post, and could write anything as the name of a bird. So
 * the names that the user sees come from the app's own list. Birds that are not in it are left out.
 */
export function useOwnNames(list, byCode) {
  return list.filter((s) => byCode.has(s.speciesCode)).map((s) => {
    const bird = byCode.get(s.speciesCode);
    return { ...s, scientificName: bird.scientific, nameEn: bird.en, nameHe: bird.he };
  });
}

/** SharedFilter.fromOthers: the Alerts tab. */
export function fromOthers(all, myId, filter) {
  return filterShared(all, filter).filter((s) => !myId || s.userId !== myId);
}

/**
 * AlertBirdDao.watchAll: a bird without a Hebrew name in the app's own list gets the one that its page
 * learned from Wikipedia.
 *
 * @param pages the saved bird pages
 */
export function followedBirds(alerts, byCode, pages) {
  const learned = new Map(pages.map((page) => [page.code, page.nameHe]));
  return new Map(alerts.map(({ speciesCode: code }) => {
    const bird = byCode.get(code);
    return [code, { ...bird, he: bird.he || learned.get(code) || '' }];
  }));
}

/** LastSpotted.find */
export function lastSpotted(alerts, own, others) {
  return alerts.map((bird) => {
    let best = { bird, lat: bird.lat, lng: bird.lng, seenAt: bird.lat == null ? 0 : bird.seenAt };
    for (const s of [...own, ...others]) {
      if (s.speciesCode === bird.speciesCode && s.lat != null && s.lng != null
          && (best.lat == null || s.timestamp > best.seenAt)) {
        best = { bird, lat: s.lat, lng: s.lng, seenAt: s.timestamp };
      }
    }
    return best;
  }).sort((a, b) => b.seenAt - a.seenAt);
}

/** NearbyBirds.pick: the newest report per species in reach, "My alerts" first. */
export function pickNearby(reports, place, radiusKm, wanted) {
  const bySpecies = new Map();
  for (const report of reports) {
    if (distanceKm(place, report) <= radiusKm) {
      const old = bySpecies.get(report.speciesCode);
      if (!old || report.seenAt > old.seenAt) {
        bySpecies.set(report.speciesCode, report);
      }
    }
  }
  return [...bySpecies.values()]
    .sort((a, b) => Number(!wanted.has(a.speciesCode)) - Number(!wanted.has(b.speciesCode)))
    .slice(0, shared.mostAlerts);
}

/** ListeningRules.isListeningHour */
export function isListeningHour(hour, from, to) {
  if (from === to) {
    return true;
  }
  return from < to ? hour >= from && hour < to : hour >= from || hour < to;
}

// BirdFacts.FAR: from here on, the middle of a part of the world says nothing about a place.
const FAR = 45;

/** BirdFacts.read. route: twelve months, with null for one that is not known, or an empty list. */
export function readFacts(facts, routes, place) {
  const [, kind, food, travel] = facts.split('|');
  return { kind, food: Number(food), travel: Number(travel), route: routes ? readRoute(routes, place) : [] };
}

function readRoute(text, place) {
  const parts = text.split('|').slice(1).map((part) => part.split(':'));
  let [chosen] = parts; // Where the bird is most common.
  let nearest = FAR;
  for (const part of place ? parts : []) {
    const turn = Math.abs(place.lng - Number(part[0])) % 360;
    const away = Math.min(turn, 360 - turn);
    if (away < nearest) {
      nearest = away;
      chosen = part;
    }
  }
  return chosen[1] === '?' ? [] : chosen[1].split(';').map((month, i) => {
    const [lat, lng, region] = month.split(',').map(Number);
    return month ? { month: i + 1, lat, lng, region } : null;
  });
}

/** BirdFacts.farthest: of the months at the end of the route, the one closest to `middle`. */
function farthest({ route }, sign, middle) {
  const known = route.filter(Boolean);
  const end = Math.max(...known.map((stop) => stop.lat * sign));
  const away = ({ month }) => Math.min(Math.abs(month - middle), 12 - Math.abs(month - middle));
  return known.filter((stop) => stop.lat * sign >= end - 3).sort((a, b) => away(a) - away(b))[0];
}
export const north = (facts) => farthest(facts, 1, 7);
export const south = (facts) => farthest(facts, -1, 1);
export const stopIn = ({ route }, month) => route[month - 1] ?? null;

/** BirdFacts.direction: 1 if they usually fly north in this month, -1 for south, 0 for neither. */
export function direction(facts, month) {
  const before = stopIn(facts, (month + 10) % 12 + 1);
  const after = stopIn(facts, month % 12 + 1);
  if (!before || !after) {
    return 0;
  }
  const moved = after.lat - before.lat;
  const least = Math.max(5, (north(facts).lat - south(facts).lat) / 4);
  return Math.abs(moved) < least ? 0 : Math.sign(moved);
}

/** A 16-bit mono WAV file, as SoundClips writes it. */
export function wav(samples, rate) {
  const view = new DataView(new ArrayBuffer(44 + samples.length * 2));
  const text = (at, value) => [...value].forEach((c, i) => view.setUint8(at + i, c.charCodeAt(0)));
  text(0, 'RIFF');
  view.setUint32(4, 36 + samples.length * 2, true);
  text(8, 'WAVEfmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 1, true);
  view.setUint32(24, rate, true);
  view.setUint32(28, rate * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  text(36, 'data');
  view.setUint32(40, samples.length * 2, true);
  // WavFile.gain: a quiet recording is made louder, so that it can be heard.
  let peak = 1 / 32767;
  for (const x of samples) {
    peak = Math.max(peak, Math.abs(x));
  }
  const gain = Math.max(1, Math.min(8, 29000 / 32767 / peak));
  samples.forEach((x, i) =>
    view.setInt16(44 + i * 2, Math.max(-1, Math.min(1, x * gain)) * 32767, true));
  return new Blob([view.buffer], { type: 'audio/wav' });
}
