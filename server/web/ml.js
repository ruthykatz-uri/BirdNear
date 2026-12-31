// The three models of the Android app, run in the browser. Same steps as AudioClassifier,
// LocationFilter and ImageClassifier in the app's ml folder. Nothing is sent anywhere.
import { loadLiteRt, loadAndCompile, Tensor } from './vendor/litert/index.js';
import shared from './generated/shared.js';
import { loadSpecies } from './species.js';
import { week, scoresBySpecies } from './core.js';

export const SAMPLES_PER_SECOND = 48_000;
export const WINDOW_LENGTH = 3 * SAMPLES_PER_SECOND;
export const PHOTO_SIDE = 224;

let runtime;
const models = {};

function open(name) {
  runtime ??= loadLiteRt(new URL('./vendor/litert/wasm/', import.meta.url).href);
  models[name] ??= runtime.then(() => download(name))
    .then((bytes) => loadAndCompile(bytes, { accelerator: 'wasm' }));
  // A download that failed is tried again next time.
  models[name].catch(() => delete models[name]);
  return models[name];
}

const addressOf = (name) =>
  new URL(`./models/${name}?v=${shared.modelVersion}`, import.meta.url);

async function download(name) {
  const answer = await fetch(addressOf(name));
  if (!answer.ok) {
    throw new Error(`Could not download ${name}`);
  }
  const bytes = new Uint8Array(await answer.arrayBuffer());
  return name === 'location_model.tflite' ? oneAtATime(bytes) : bytes;
}

// The location model says "any number of places at a time", written as a size of -1. The browser's
// runtime refuses that, so every such size in the file becomes 1.
function oneAtATime(bytes) {
  const view = new DataView(bytes.buffer);
  for (let i = 0; i + 12 <= bytes.length; i += 4) {
    if (view.getInt32(i, true) === 2 && view.getInt32(i + 4, true) === -1) {
      view.setInt32(i + 4, 1, true);
    }
  }
  return bytes;
}

async function run(name, values, shape) {
  const model = await open(name);
  const input = new Tensor(values, shape);
  const outputs = await model.run(input);
  const result = (await outputs[0].data()).slice();
  input.delete();
  outputs.forEach((o) => o.delete());
  return result;
}

/** A score from 0 to 1 for every line of species.txt. @param sound 3 seconds, numbers from -1 to 1 */
export async function classifySound(sound) {
  const scores = await run('sound_model.tflite', sound, [1, sound.length]);
  return Float32Array.from(scores, (x) => 1 / (1 + Math.exp(-x)));
}

/** How likely each species is at this place in this season, from 0 to 1. */
export const placeChances = (lat, lng, date = new Date()) =>
  run('location_model.tflite', Float32Array.of(lat, lng, week(date)), [1, 3]);

/** A number from 0 to 1 per species, to multiply the scores by: does the bird live here now? */
export async function placeWeights(lat, lng, date = new Date()) {
  return Float32Array.from(await placeChances(lat, lng, date), (x) => Math.min(1, x / shared.livesHere));
}

/** True if asking about a place needs no download any more. */
export async function knowsPlaces() {
  return Boolean(models['location_model.tflite']
    || await globalThis.caches?.match(addressOf('location_model.tflite')));
}

/** @param source anything a canvas can draw. Only the square in the middle is used. */
export async function classifyPhoto(source) {
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = PHOTO_SIDE;
  const context = canvas.getContext('2d', { willReadFrequently: true });
  const side = Math.min(source.width, source.height);
  context.drawImage(source, (source.width - side) / 2, (source.height - side) / 2, side, side,
    0, 0, PHOTO_SIDE, PHOTO_SIDE);
  const rgba = context.getImageData(0, 0, PHOTO_SIDE, PHOTO_SIDE).data;
  const rgb = new Uint8Array(PHOTO_SIDE * PHOTO_SIDE * 3);
  for (let i = 0, j = 0; i < rgba.length; i += 4) {
    rgb[j++] = rgba[i];
    rgb[j++] = rgba[i + 1];
    rgb[j++] = rgba[i + 2];
  }
  const out = await run('photo_model.tflite', rgb, [1, PHOTO_SIDE, PHOTO_SIDE, 3]);
  const { photoLines, lines } = await loadSpecies();
  return scoresBySpecies(out, photoLines, lines.length);
}
