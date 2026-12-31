// MainActivity: the five tabs, the top bar, and what runs while the app is open.
import * as backend from './backend.js';
import { prefs, wasAskedToShare } from './store.js';
import { useOwnNames } from './core.js';
import { loadSpecies } from './species.js';
import { register, show, tab, go, back } from './router.js';
import { detectScreen, cameraScreen, resultScreen } from './detect.js';
import { mapScreen } from './map.js';
import { alertsScreen, sightingsScreen } from './sightings.js';
import { gameScreen } from './gamescreen.js';
import { birdScreen } from './bird.js';
import { routeScreen } from './route.js';
import { settingsScreen, shareNotice, textScreen, welcome } from './settings.js';
import { checkNearby } from './alerts.js';
import { sharePending } from './sharing.js';
import { findPlace } from './place.js';
import { t, language } from './texts.js';
import { el, icon, iconButton, state, changed, message } from './ui.js';

const TABS = [['detect', 'mic', 'tab_detect'], ['map', 'map', 'tab_map'],
  ['alerts', 'bell', 'tab_alerts'], ['sightings', 'list', 'tab_sightings'],
  ['game', 'trophy', 'tab_game']];
const TITLES = { result: 'result_screen', camera: 'camera_screen', bird: 'bird_screen', route: 'route_title',
  settings: 'settings_screen', text: 'settings_screen' };

function frame(name, canGoBack, root) {
  document.documentElement.lang = language();
  document.documentElement.dir = language() === 'he' ? 'rtl' : 'ltr';
  const current = TABS.find(([screen]) => screen === name);
  document.querySelector('header').replaceChildren(...[
    canGoBack && iconButton('back', language() === 'he' ? 'חזרה' : 'Back', back, 'quiet flip'),
    el('h1', {}, current ? t(current[2]) : t(TITLES[name])),
    name !== 'settings' && name !== 'text'
      && iconButton('settings', t('settings_screen'), () => go('settings'), 'quiet'),
  ].filter(Boolean));
  document.querySelector('nav').replaceChildren(...TABS.map(([screen, picture, label]) => el('button',
    { type: 'button', 'aria-current': screen === root ? 'page' : false, onclick: () => tab(screen) },
    icon(picture), el('span', {}, t(label)))));
}

register({ detect: detectScreen, camera: cameraScreen, result: resultScreen, map: mapScreen, alerts: alertsScreen,
  sightings: sightingsScreen, game: gameScreen, bird: birdScreen, route: routeScreen, settings: settingsScreen,
  text: textScreen }, frame);

let stopWatching;
function onUser(user) {
  state.user = user;
  stopWatching?.();
  stopWatching = backend.watchNewest(async (list) => {
    state.everyone = useOwnNames(list, (await loadSpecies()).byCode);
    changed();
    checkNearby();
  }, (error) => console.warn(error));
  changed();
  sharePending();
}

async function connect() {
  try {
    state.online = await backend.start(onUser);
  } catch (error) {
    console.warn(error); // No internet. Identifying and the saved birds still work.
  }
  changed();
}

async function start() {
  show();
  // Whoever used the page before sharing was automatic did not see the welcome page about it.
  if (!wasAskedToShare()) {
    shareNotice(() => {});
  }
  if (prefs.alerts) {
    findPlace().then(checkNearby);
  }
  await connect();
}

// Internet.watch: some screens say that there is no internet.
window.addEventListener('offline', changed);
window.addEventListener('online', () => {
  changed();
  if (!state.online) {
    connect();
  }
  sharePending();
});
// The app came back to the screen: check again what is near.
document.addEventListener('visibilitychange', () => {
  if (!document.hidden && prefs.alerts) {
    findPlace().then(checkNearby);
  }
});
window.addEventListener('unhandledrejection', (event) => {
  console.error(event.reason);
  message(t('action_failed'));
});

navigator.serviceWorker?.register('sw.js').catch((error) => console.warn(error));

if (prefs.onboardingDone) {
  start();
} else {
  document.documentElement.lang = language();
  document.documentElement.dir = language() === 'he' ? 'rtl' : 'ltr';
  welcome(start);
}
