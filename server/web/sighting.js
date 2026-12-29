// Builds a sighting exactly as the Android app writes it (SharedSighting.java, ShareWorker.java) and
// as firestore.rules demands. Keep the three in step.

// The same birds as PublicPlace.java: their place is blurred to about 10 km.
const SENSITIVE = new Set(['eurgri1', 'cinvul1', 'goleag', 'impeag1', 'whteag', 'osprey', 'perfal',
  'leskes1', 'eueowl1', 'brfowl1']);

export function blur(degrees, speciesCode) {
  const steps = SENSITIVE.has(speciesCode) ? 10 : 100;
  return Math.round(degrees * steps) / steps;
}

const BASE32 = '0123456789bcdefghjkmnpqrstuvwxyz';

export function geohash(lat, lng, length = 5) {
  const ranges = [[-180, 180], [-90, 90]];
  const values = [lng, lat];
  let hash = '';
  let bits = 0;
  let value = 0;
  for (let i = 0; hash.length < length; i++) {
    const range = ranges[i % 2];
    const middle = (range[0] + range[1]) / 2;
    const upper = values[i % 2] > middle;
    range[upper ? 0 : 1] = middle;
    value = value * 2 + (upper ? 1 : 0);
    if (++bits === 5) {
      hash += BASE32[value];
      bits = 0;
      value = 0;
    }
  }
  return hash;
}

export function buildSighting(bird, place, user, now) {
  const lat = blur(place.lat, bird.code);
  const lng = blur(place.lng, bird.code);
  const firstName = (user.name || '').trim().split(/\s+/)[0].slice(0, 40);
  return {
    speciesCode: bird.code,
    scientificName: bird.scientific,
    nameEn: bird.en || null,
    nameHe: bird.he || null,
    confidence: 1,
    source: 'MANUAL',
    timestamp: now,
    lat,
    lng,
    geohash: geohash(lat, lng),
    userId: user.uid,
    userName: firstName || null,
    photoUrl: null,
    audioUrl: null,
    reportCount: 0,
    hidden: false,
  };
}

/** Kilometres between two places. */
export function distanceKm(a, b) {
  const rad = Math.PI / 180;
  const h = Math.sin((b.lat - a.lat) * rad / 2) ** 2
    + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin((b.lng - a.lng) * rad / 2) ** 2;
  return 12742 * Math.asin(Math.sqrt(h));
}
