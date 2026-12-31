// DetectFragment, DetectViewModel, CameraFragment and ResultFragment of the Android app.
import shared from './generated/shared.js';
import settings from './vendor/settings.js';
import * as backend from './backend.js';
import * as store from './store.js';
import { prefs } from './store.js';
import { loadSpecies } from './species.js';
import { isBirdOfPrey } from './facts.js';
import { classifySound, classifyPhoto, placeWeights } from './ml.js';
import { GuessCollector, wav } from './core.js';
import { findPlace, recentPlace } from './place.js';
import { record, unlock } from './recorder.js';
import { listening, startListening, stopListeningAlways } from './listening.js';
import { saveSighting } from './sharing.js';
import { t, q, birdName, language } from './texts.js';
import { el, icon, button, iconButton, message, play, stopPlaying, watch, ago, companion } from './ui.js';
import { go, back, replace, tab } from './router.js';
import { play as playGame, dayOf } from './game.js';
import { celebrate } from './gamescreen.js';

const weightsFor = (place) => (place ? placeWeights(place.lat, place.lng) : null);

let stop = null; // Set while the Listen button records.
let starting = false;
let cancelled = false;

async function identifySound(update) {
  const { lines } = await loadSpecies();
  const collector = new GuessCollector(lines);
  const startedAt = Date.now();
  findPlace();
  let sure = false;
  let failure = null;
  const best = async () => collector.best(shared.guessesToShow, await weightsFor(recentPlace()));
  listening.microphoneBusy = true;
  cancelled = false;
  return new Promise((resolve, reject) => {
    record({
      maxWindows: shared.maxWindows,
      onLevel: (value) => update(value),
      onWindow: async (sound, enough) => {
        if (cancelled || sure) {
          return;
        }
        try {
          collector.add(await classifySound(sound), sound);
          const [first] = await best();
          if (first && first.confidence * 100 >= prefs.threshold) {
            sure = true;
            enough();
          }
        } catch (error) {
          failure = error;
          enough();
        }
      },
      onEnd: async () => {
        stop = null;
        listening.microphoneBusy = false;
        if (cancelled) {
          resolve(null);
          return;
        }
        if (failure) {
          reject(failure);
          return;
        }
        best().then((guesses) =>
          resolve({ guesses, time: startedAt, place: recentPlace(), photo: null }), reject);
      },
    }).then((stopper) => {
      stop = stopper;
      if (cancelled) {
        stop();
      }
    }, (error) => {
      listening.microphoneBusy = false;
      reject(error);
    });
  });
}

export function detectScreen(root) {
  const title = el('h2', {}, t('detect_title'));
  const text = el('p', {}, t('detect_text'));
  const rings = el('div', { class: 'rings' }, el('i'), el('i'));
  const wave = el('div', { class: 'wave' }, Array.from({ length: 32 }, () => el('i')));
  const listen = el('button', { type: 'button', class: 'listen', 'aria-label': t('listen_button') },
    icon('mic'));
  const recent = el('div', { class: 'recent' });
  const game = el('button', { type: 'button', class: 'card gamecard', onclick: () => tab('game') });
  let gone = false;

  const showListening = (on) => {
    title.textContent = t(on ? 'listening_title' : 'detect_title');
    text.textContent = t(on ? 'listening_text' : 'detect_text');
    listen.replaceChildren(icon(on ? 'stop' : 'mic'));
    listen.setAttribute('aria-label', t(on ? 'stop_button' : 'listen_button'));
    root.classList.toggle('busy', on);
  };

  const levels = [];
  const update = (value) => {
    levels.push(value);
    if (levels.length % 6 === 0) {
      levels.splice(0, levels.length - 192);
      [...wave.children].forEach((bar, i) => {
        const at = levels.length - (32 - i) * 6;
        bar.style.height = `${8 + 92 * (levels[at] ?? 0)}%`;
      });
    }
  };

  listen.addEventListener('click', async () => {
    if (stop) {
      stop();
      return;
    }
    if (starting) {
      return;
    }
    starting = true;
    unlock();
    stopPlaying();
    showListening(true);
    let result;
    // The models start downloading now, while the microphone listens.
    if (!localStorage.getItem('birdnear.modelsReady')) {
      message(t('getting_ready'));
    }
    try {
      result = await identifySound(update);
      localStorage.setItem('birdnear.modelsReady', '1');
    } catch (error) {
      console.warn(error);
      message(t(error.name === 'NotAllowedError' ? 'microphone_needed' : 'listening_failed'));
    }
    starting = false;
    if (gone) {
      return;
    }
    showListening(false);
    if (result?.guesses.length) {
      navigator.vibrate?.(50);
      go('result', result);
    } else if (result) {
      message(t('nothing_found'));
    }
  });

  const always = el('input', { type: 'checkbox', role: 'switch', onchange: () => {
    if (always.checked) {
      cancelListening();
      startListening();
    } else {
      stopListeningAlways();
    }
  } });

  root.append(title, text, el('div', { class: 'stage' }, rings, listen), wave,
    button([icon('camera'), ' ', t('open_camera')], () => go('camera'), 'tonal'),
    el('label', { class: 'switch' }, t('always_listen'), always),
    el('p', { class: 'note' }, t('always_listen_hint')),
    el('p', { class: 'note', 'data-paused': '' }), game, recent);

  const drawRecent = async () => {
    always.checked = listening.on;
    root.querySelector('[data-paused]').textContent =
      listening.on && listening.paused ? t('listening_paused') : '';
    const sightings = await store.sightings();
    const played = playGame(sightings, dayOf(Date.now()));
    game.replaceChildren(companion(played), el('span', { class: 'grow' },
      el('strong', {}, t('recent_line', t('game_level', played.level), t('stages')[played.stage])),
      el('small', {}, t('game_card', played.goalsDone, played.goals.length))));
    if (!sightings.length) {
      recent.replaceChildren();
      return;
    }
    const species = new Set(sightings.map((s) => s.speciesCode)).size;
    recent.replaceChildren(el('h3', {}, t('recent')),
      el('p', { class: 'note' }, t('recent_line', q('species_count', species),
        q('sighting_count', sightings.length))),
      ...sightings.slice(0, 3).map((s) => button(
        t('recent_line', birdName({ en: s.nameEn, he: s.nameHe, scientific: s.scientificName }),
          ago(s.timestamp)), () => go('bird', { code: s.speciesCode }), 'plain')));
  };
  drawRecent();
  const unwatch = watch(drawRecent);
  findPlace();

  return () => {
    gone = true;
    unwatch();
    cancelListening();
  };
}

/** Stops without a result, for example when the user leaves the screen. */
function cancelListening() {
  cancelled = true;
  stop?.();
}

/** A picture from a file, smaller, and as a JPEG to keep. */
async function readPhoto(file) {
  const image = new Image();
  image.src = URL.createObjectURL(file);
  try {
    await image.decode();
  } finally {
    URL.revokeObjectURL(image.src);
  }
  const scale = Math.min(1, 1024 / Math.max(image.naturalWidth, image.naturalHeight));
  const canvas = el('canvas', { width: Math.round(image.naturalWidth * scale),
    height: Math.round(image.naturalHeight * scale) });
  canvas.getContext('2d').drawImage(image, 0, 0, canvas.width, canvas.height);
  const blob = await new Promise((done) => canvas.toBlob(done, 'image/jpeg', 0.85));
  return { canvas, blob };
}

export function cameraScreen(root) {
  let gone = false;
  const busy = el('p', { class: 'note', hidden: true }, t('getting_ready'));
  const picker = (label, camera, style) => {
    const input = el('input', { type: 'file', accept: 'image/*', hidden: true,
      capture: camera ? 'environment' : false });
    if (camera) {
      // The place is asked for while the user aims. A gallery picture may be from anywhere.
      input.addEventListener('click', () => findPlace());
    }
    input.addEventListener('change', async () => {
      const file = input.files[0];
      input.value = '';
      if (!file) {
        return;
      }
      busy.hidden = false;
      try {
        const { canvas, blob } = await readPhoto(file);
        const { lines } = await loadSpecies();
        const collector = new GuessCollector(lines);
        collector.add(await classifyPhoto(canvas), null);
        const place = camera ? await findPlace() : null;
        const guesses = collector.best(shared.guessesToShow, await weightsFor(place));
        if (gone) {
          return;
        }
        if (guesses.length) {
          replace('result', { guesses, time: Date.now(), place, photo: blob });
          return;
        }
        message(t('nothing_in_photo'));
      } catch (error) {
        console.warn(error);
        message(t('photo_failed'));
      }
      busy.hidden = true;
    });
    return el('label', { class: `button ${style}` }, label, input);
  };
  root.append(el('h2', {}, t('camera_screen')), el('p', {}, t('welcome_photo_text')),
    picker(t('take_photo'), true, ''), picker(t('from_gallery'), false, 'tonal'), busy);
  return () => {
    gone = true;
  };
}

/** OnlineIdentifier: asks the online AI. Only birds the app knows are shown. */
async function askOnline(result) {
  const sound = result.guesses[0].sound;
  const file = result.photo ?? wav(sound, 48_000);
  const data = await new Promise((done) => {
    const reader = new FileReader();
    reader.onload = () => done(reader.result.split(',')[1]);
    reader.readAsDataURL(file);
  });
  const answer = await backend.call('identifyOnline', { kind: result.photo ? 'image' : 'audio', data });
  const { lines } = await loadSpecies();
  return (answer.guesses ?? []).flatMap((guess) => {
    const bird = lines.find((b) => b?.scientific.toLowerCase() === guess.scientificName.toLowerCase());
    return bird ? [{ bird, confidence: guess.confidence, sound }] : [];
  });
}

export function resultScreen(root, result) {
  result.chosen ??= 0;
  const { guesses, photo } = result;
  const sure = guesses[0].confidence * 100 >= prefs.threshold;
  const url = photo && URL.createObjectURL(photo);
  const percent = new Intl.NumberFormat(language(), { style: 'percent' });
  const rows = guesses.map((guess, i) => {
    const name = birdName(guess.bird);
    const prey = el('small', { hidden: true }, t('bird_of_prey'));
    isBirdOfPrey(guess.bird.code).then((is) => {
      prey.hidden = !is;
    }, (error) => console.warn(error));
    return el('div', { class: 'card guess', role: 'radio', tabindex: '0', onclick: () => {
      result.chosen = i;
      mark();
    } },
    el('div', { class: 'grow' }, el('strong', {}, name),
      el('small', { dir: 'ltr' }, guess.bird.scientific), prey,
      el('progress', { max: '1', value: guess.confidence })),
    el('span', { 'aria-label': t('confidence_description', percent.format(guess.confidence)) },
      percent.format(guess.confidence)),
    guess.sound && iconButton('play', t('play_sound_of', name), (event) => {
      event.stopPropagation();
      play(wav(guess.sound, 48_000));
    }),
    iconButton('info', t('about_bird', name), (event) => {
      event.stopPropagation();
      go('bird', { code: guess.bird.code });
    }));
  });
  const mark = () => rows.forEach((row, i) => row.setAttribute('aria-checked', i === result.chosen));
  mark();

  const ask = !sure && !result.fromOnline && settings.functions && backend.ready
    && button(t('ask_online'), async () => {
      ask.disabled = true;
      ask.textContent = t('asking');
      try {
        const answer = await askOnline(result);
        if (answer.length) {
          replace('result', { ...result, guesses: answer, chosen: 0, fromOnline: true });
          return;
        }
        message(t('ask_nothing'));
      } catch (error) {
        console.warn(error);
        message(t('ask_failed'));
      }
      ask.disabled = false;
      ask.textContent = t('ask_online');
    }, 'tonal');

  const parts = [el('h2', {}, t(result.fromOnline ? 'result_online'
    : !sure ? 'result_unsure' : photo ? 'result_photo' : 'result_sure')),
  url && el('img', { class: 'photo', src: url, alt: '' }),
  el('div', { role: 'radiogroup' }, rows),
  ask,
  button(t('save_sighting'), async () => {
    const guess = guesses[result.chosen];
    try {
      const reward = await saveSighting({ bird: guess.bird, confidence: guess.confidence,
        source: photo ? 'PHOTO' : 'SOUND', time: result.time, place: result.place,
        sound: guess.sound ? wav(guess.sound, 48_000) : null, photo });
      back();
      celebrate(guess.bird, reward);
    } catch (error) {
      console.warn(error);
      message(t('action_failed'));
    }
  }),
  button(t('not_sure'), back, 'tonal'),
  el('p', { class: 'note' }, t(result.fromOnline ? 'online_credit'
    : photo ? 'photo_credit' : 'birdnet_credit'))];
  root.append(...parts.filter(Boolean));
  return () => {
    stopPlaying();
    if (url) {
      URL.revokeObjectURL(url);
    }
  };
}
