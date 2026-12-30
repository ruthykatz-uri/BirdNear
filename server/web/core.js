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
