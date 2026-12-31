// What stays on the iPhone: settings (AppPreferences in the app) in localStorage, and sightings,
// "My alerts" and bird pages (the app's database) in IndexedDB.
import shared from './generated/shared.js';

const get = (key, fallback) => {
  const value = localStorage.getItem(`birdnear.${key}`);
  return value === null ? fallback : JSON.parse(value);
};
const set = (key, value) => localStorage.setItem(`birdnear.${key}`, JSON.stringify(value));

export const prefs = {
  onboardingDone: false,
  share: false,
  alerts: false,
  radius: shared.defaultRadiusKm,
  threshold: shared.defaultThreshold,
  blocked: [],
  reported: [],
  language: '',
  from: 0,
  to: 0,
  lastPlace: null,
  lastPlaceTime: 0,
  safetyShown: false,
  told: {},
};
for (const key of Object.keys(prefs)) {
  const fallback = prefs[key];
  // A new name whenever the rules change, so that sharing stops until the user agrees again.
  const name = key === 'share' ? 'share_terms' : key;
  Object.defineProperty(prefs, key, {
    get: () => get(name, fallback),
    set: (value) => set(name, value),
  });
}

/** True after "I agree" or "Not now". From then on only the switch in the settings changes it. */
export const wasAskedToShare = () => localStorage.getItem('birdnear.share_terms') !== null;

/** The last place only if it is from the last half hour. */
export function freshPlace() {
  const age = Date.now() - prefs.lastPlaceTime;
  return age >= 0 && age < 30 * 60 * 1000 ? prefs.lastPlace : null;
}

let opening;
function database() {
  opening ??= new Promise((resolve, reject) => {
    const request = indexedDB.open('birdnear', 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore('sightings', { keyPath: 'id' });
      request.result.createObjectStore('alerts', { keyPath: 'speciesCode' });
      request.result.createObjectStore('birds', { keyPath: 'code' });
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  return opening;
}

async function ask(name, mode, action) {
  const db = await database();
  return new Promise((resolve, reject) => {
    const transaction = db.transaction(name, mode);
    const request = action(transaction.objectStore(name));
    transaction.oncomplete = () => resolve(request.result);
    transaction.onerror = () => reject(transaction.error);
  });
}

export const all = (name) => ask(name, 'readonly', (s) => s.getAll());
export const one = (name, key) => ask(name, 'readonly', (s) => s.get(key));
export const put = (name, value) => ask(name, 'readwrite', (s) => s.put(value));
export const drop = (name, key) => ask(name, 'readwrite', (s) => s.delete(key));

export const sightings = async () => (await all('sightings')).sort((a, b) => b.timestamp - a.timestamp);

/** AlertBirds.record */
export async function recordAlert(bird, lat, lng, seenAt) {
  const alert = (await one('alerts', bird.code))
    ?? { speciesCode: bird.code, lat: null, lng: null, seenAt: 0 };
  Object.assign(alert, { nameEn: bird.en, nameHe: bird.he, addedAt: Date.now() });
  move(alert, lat, lng, seenAt);
  await put('alerts', alert);
}

/** AlertBirds.spotted: a newer place for a bird that is already in the list. */
export async function spotted(code, lat, lng, seenAt) {
  const alert = await one('alerts', code);
  if (alert && move(alert, lat, lng, seenAt)) {
    await put('alerts', alert);
  }
}

function move(alert, lat, lng, seenAt) {
  if (lat == null || lng == null || (alert.lat != null && seenAt < alert.seenAt)) {
    return false;
  }
  Object.assign(alert, { lat, lng, seenAt });
  return true;
}
