// ListeningService.java, as far as a web page can: it listens only while it stays on the screen.
import shared from './generated/shared.js';
import * as store from './store.js';
import { prefs, freshPlace } from './store.js';
import { loadSpecies } from './species.js';
import { classifySound, placeWeights } from './ml.js';
import { GuessCollector, HOUR, isListeningHour, wav } from './core.js';
import { findPlace } from './place.js';
import { record, unlock } from './recorder.js';
import { saveSighting } from './sharing.js';
import { announce } from './alerts.js';
import { t, birdName } from './texts.js';
import { message, changed, isPlaying } from './ui.js';

export const listening = { on: false, paused: false, microphoneBusy: false };
const lastSaved = new Map();
let timer;
let stopRecording;
let wakeLock;

export async function startListening() {
  if (listening.on) {
    return;
  }
  unlock();
  listening.on = true;
  changed();
  message(t('always_listen_started'));
  wakeLock = await navigator.wakeLock?.request('screen').catch(() => null);
  findPlace();
  turn();
}

export function stopListeningAlways(reason) {
  if (!listening.on) {
    return;
  }
  listening.on = false;
  clearTimeout(timer);
  stopRecording?.();
  wakeLock?.release().catch(() => {});
  if (reason) {
    message(`${t('listening_stopped')}. ${t(reason)}`, { forever: true, action: () => {}, label: '✕' });
  }
  changed();
}

async function turn() {
  if (!listening.on) {
    return;
  }
  const paused = !isListeningHour(new Date().getHours(), prefs.from, prefs.to);
  if (paused !== listening.paused) {
    listening.paused = paused;
    changed();
  }
  if (!paused && !listening.microphoneBusy && !isPlaying()) {
    try {
      stopRecording = await record({
        maxWindows: 1,
        onWindow: heard,
        onEnd: schedule,
      });
      return;
    } catch (error) {
      console.warn(error);
      stopListeningAlways('listening_failed');
      return;
    }
  }
  schedule();
}

function schedule() {
  clearTimeout(timer);
  if (listening.on) {
    timer = setTimeout(turn, shared.listeningPauseMs);
  }
}

async function heard(sound) {
  const { lines } = await loadSpecies();
  const collector = new GuessCollector(lines);
  collector.add(await classifySound(sound), sound);
  // An older place is good enough to know which birds live here, but not to say where this one was.
  const area = prefs.lastPlace;
  const place = freshPlace();
  const [best] = collector.best(1, area ? await placeWeights(area.lat, area.lng) : null);
  const now = Date.now();
  if (!best || best.confidence < Math.max(prefs.threshold / 100, shared.leastSureToSave)
      || now - (lastSaved.get(best.bird.code) ?? 0) < HOUR) {
    return;
  }
  lastSaved.set(best.bird.code, now);
  await saveSighting({ bird: best.bird, confidence: best.confidence, source: 'SOUND', time: now,
    place, sound: wav(best.sound, 48_000) });
  await store.recordAlert(best.bird, place?.lat ?? null, place?.lng ?? null, now);
  announce(best.bird.code, t('heard_title', birdName(best.bird)), t('heard_text'));
  findPlace();
  changed();
}

document.addEventListener('visibilitychange', () => {
  if (document.hidden) {
    stopListeningAlways('listening_stopped_battery');
  }
});
