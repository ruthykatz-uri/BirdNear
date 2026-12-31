// SightingRepository.java and ShareWorker.java: saving, sharing and deleting the user's own birds.
import * as backend from './backend.js';
import * as store from './store.js';
import { prefs } from './store.js';
import { buildSighting } from './sighting.js';
import { reward } from './game.js';
import { loadSpecies } from './species.js';
import { state, changed } from './ui.js';

const ANYBODY = 'anybody';

/** @returns what the bird brought in the game, see reward() in game.js */
export async function saveSighting({ bird, confidence, source, time, place, sound, photo }) {
  const sighting = {
    id: crypto.randomUUID(),
    speciesCode: bird.code,
    scientificName: bird.scientific,
    nameEn: bird.en,
    nameHe: bird.he,
    confidence,
    source,
    timestamp: time,
    lat: place?.lat ?? null,
    lng: place?.lng ?? null,
    sound: sound ?? null,
    photo: photo ?? null,
    isPublic: false,
    // Waiting to be shared, by this account. Before the first connection there is none yet.
    shareBy: prefs.share ? state.user?.uid ?? ANYBODY : null,
  };
  const before = await store.sightings();
  await store.put('sightings', sighting);
  changed();
  sharePending();
  return reward(before, sighting);
}

let sharing = false;
let again = false;
/** Posts what is waiting. It runs again when the internet comes back and when the app opens. */
export async function sharePending() {
  again = true; // Another bird may be saved while the last one is still on its way.
  if (sharing) {
    return;
  }
  sharing = true;
  while (again && backend.ready && state.user && prefs.share) {
    again = false;
    const waiting = (await store.sightings())
      // The user may have changed their account while the phone was offline.
      .filter((s) => s.shareBy === state.user.uid || s.shareBy === ANYBODY);
    for (const s of waiting) {
      // A bird that could not be shared does not hold up the others.
      await share(s).catch((error) => console.warn('Could not share a sighting', error));
    }
  }
  sharing = false;
}

async function share(s) {
  if (!prefs.share) {
    return; // Turned off meanwhile.
  }
  const { byCode } = await loadSpecies();
  const bird = byCode.get(s.speciesCode);
  const place = s.lat == null ? null : { lat: s.lat, lng: s.lng };
  await backend.post(s.id, buildSighting(bird, place, state.user, s.timestamp,
    { confidence: s.confidence, source: s.source }), s.photo, s.sound);
  // It may have been deleted while it was being posted.
  if (await store.one('sightings', s.id)) {
    await store.put('sightings', { ...s, isPublic: true, shareBy: null });
  } else {
    await backend.remove(s.id);
  }
  changed();
}

/** Shares birds again whose posts were taken back when the user signed in, see backend.signIn. */
export async function shareAgain(ids) {
  for (const id of ids) {
    const sighting = await store.one('sightings', id);
    if (sighting) {
      await store.put('sightings', { ...sighting, isPublic: false, shareBy: state.user.uid });
    }
  }
  sharePending();
}

export async function deleteSighting(sighting) {
  await store.drop('sightings', sighting.id);
  changed();
  if (sighting.isPublic && state.user) {
    backend.remove(sighting.id).catch((error) => console.warn(error));
  }
}
