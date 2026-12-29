// SightingRepository.java and ShareWorker.java: saving, sharing and deleting the user's own birds.
import * as backend from './backend.js';
import * as store from './store.js';
import { prefs } from './store.js';
import { buildSighting } from './sighting.js';
import { loadSpecies } from './species.js';
import { state, changed, signedIn } from './ui.js';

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
    // Waiting to be shared, by this account.
    shareBy: prefs.share && signedIn() ? state.user.uid : null,
  };
  await store.put('sightings', sighting);
  changed();
  sharePending();
}

let sharing = false;
/** Posts what is waiting. It runs again when the internet comes back and when the app opens. */
export async function sharePending() {
  if (sharing || !backend.ready || !signedIn() || !prefs.share) {
    return;
  }
  sharing = true;
  try {
    const { byCode } = await loadSpecies();
    for (const s of await store.sightings()) {
      // The user may have changed their account while the phone was offline.
      if (s.shareBy !== state.user.uid) {
        continue;
      }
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
  } catch (error) {
    console.warn('Could not share a sighting', error);
  }
  sharing = false;
}

export async function deleteSighting(sighting) {
  await store.drop('sightings', sighting.id);
  changed();
  if (sighting.isPublic && signedIn()) {
    backend.remove(sighting.id).catch((error) => console.warn(error));
  }
}
