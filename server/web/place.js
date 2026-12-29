// LocationFinder.java: where the iPhone is, asked for only while the page is open.
import { prefs } from './store.js';

/** A place older than this is not saved with a bird: the user may have moved since. */
const OLDEST = 10 * 60 * 1000;

let last = null;

/** @returns {Promise<{lat, lng, time}|null>} */
export function findPlace() {
  return new Promise((resolve) => {
    if (!navigator.geolocation) {
      resolve(null);
      return;
    }
    navigator.geolocation.getCurrentPosition((position) => {
      last = { lat: position.coords.latitude, lng: position.coords.longitude, time: Date.now() };
      prefs.lastPlace = { lat: last.lat, lng: last.lng };
      prefs.lastPlaceTime = last.time;
      resolve(last);
    }, () => resolve(null), { enableHighAccuracy: true, timeout: 20000, maximumAge: 60000 });
  });
}

export const recentPlace = () => (last && Date.now() - last.time < OLDEST ? last : null);
