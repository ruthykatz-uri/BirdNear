// NearbyCheckWorker.java and Alerts.java, while the page is open.
import settings from './vendor/settings.js';
import * as backend from './backend.js';
import * as store from './store.js';
import { prefs } from './store.js';
import { loadSpecies } from './species.js';
import { DAY, HOUR, pickNearby } from './core.js';
import { t, birdName, language } from './texts.js';
import { state, message, changed } from './ui.js';
import { go } from './router.js';

let checking = false;
let again = false;
let lastEbird = 0;

const wasTold = (code) => Date.now() - (prefs.told[code] ?? 0) < DAY;

export function announce(code, title, text) {
  message(`${title} · ${text}`, { action: () => go('bird', { code }), label: t('about_short') });
  navigator.vibrate?.(200);
}

export async function checkNearby() {
  if (checking) {
    again = true;
    return;
  }
  checking = true;
  try {
    await check();
  } catch (error) {
    console.warn('Could not check for birds nearby', error);
  }
  checking = false;
  if (again) {
    again = false;
    checkNearby();
  }
}

async function check() {
  const place = prefs.lastPlace;
  if (!prefs.alerts || !place) {
    return;
  }
  const { byCode } = await loadSpecies();
  const now = Date.now();
  const reports = [];
  for (const s of state.everyone) {
    // The name comes from the app's own list. Whoever posted could write anything.
    const bird = byCode.get(s.speciesCode);
    if (bird && s.lat != null && s.lng != null && s.userId !== state.user?.uid
        && now - s.timestamp < DAY && !prefs.reported.includes(s.id)
        && !prefs.blocked.includes(s.userId)) {
      reports.push({ speciesCode: s.speciesCode, lat: s.lat, lng: s.lng, seenAt: s.timestamp });
    }
  }
  // The server keeps eBird's answer for an hour, so there is no use in asking more often.
  if (settings.functions && backend.ready && now - lastEbird >= HOUR) {
    lastEbird = now;
    const answer = await backend.call('ebirdNearby',
      { ...place, radiusKm: prefs.radius, language: language() });
    for (const o of answer.observations ?? []) {
      reports.push({ speciesCode: o.speciesCode, lat: o.lat, lng: o.lng,
        seenAt: Date.parse(String(o.observedAt).replace(' ', 'T')) || 0 });
    }
  }
  // Birds already in "My alerts" get their newest place, however far it is.
  for (const r of reports) {
    await store.spotted(r.speciesCode, r.lat, r.lng, r.seenAt);
  }
  const wanted = new Set((await store.all('alerts')).map((a) => a.speciesCode));
  const fresh = reports.filter((r) => !wasTold(r.speciesCode) && byCode.has(r.speciesCode));
  for (const r of pickNearby(fresh, place, prefs.radius, wanted)) {
    const bird = byCode.get(r.speciesCode);
    await store.recordAlert(bird, r.lat, r.lng, r.seenAt);
    prefs.told = { ...Object.fromEntries(Object.entries(prefs.told)
      .filter(([, time]) => now - time < DAY)), [r.speciesCode]: now };
    announce(r.speciesCode, t('alert_title', birdName(bird)), t('alert_text', prefs.radius));
    changed();
  }
}
