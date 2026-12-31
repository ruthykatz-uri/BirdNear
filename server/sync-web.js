// Copies into web/ everything the iPhone page shares with the Android app: texts, bird lists, models
// and numbers. Run "npm run sync-web" after changing the Android app. Publishing runs it by itself.
// "node sync-web.js --check" changes nothing and fails when the committed copies are out of date.
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const android = path.join(root, 'app', 'src', 'main');
const web = path.join(__dirname, 'web');
const check = process.argv.includes('--check');
const stale = [];

const read = (file) => fs.readFileSync(file, 'utf8').replace(/\r\n/g, '\n');
const java = (name) => read(path.join(android, 'java', 'com', 'yourname', 'birdnear', name));

/** A committed copy: written, or with --check compared. */
function keep(name, content) {
  const target = path.join(web, name);
  if (check) {
    if (!fs.existsSync(target) || read(target) !== content) {
      stale.push(name);
    }
    return;
  }
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.writeFileSync(target, content);
}

/** A large or downloaded file that Git does not save. */
function copy(from, name) {
  if (check) {
    return;
  }
  const target = path.join(web, name);
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.cpSync(from, target, { recursive: true });
}

/** Android's way of writing a text in strings.xml, turned into plain text. */
function plain(value) {
  return value.trim()
    .replace(/^"([\s\S]*)"$/, '$1')
    .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
    .replace(/\\n/g, '\n').replace(/\\(['"@?])/g, '$1');
}

function strings(folder) {
  const xml = read(path.join(android, 'res', folder, 'strings.xml')).replace(/<!--[\s\S]*?-->/g, '');
  const all = {};
  const items = (body) => [...body.matchAll(/<item([^>]*)>([\s\S]*?)<\/item>/g)];
  for (const [, name, value] of xml.matchAll(/<string name="(\w+)"[^>]*>([\s\S]*?)<\/string>/g)) {
    all[name] = plain(value);
  }
  for (const [, name, body] of xml.matchAll(/<plurals name="(\w+)">([\s\S]*?)<\/plurals>/g)) {
    all[name] = Object.fromEntries(items(body)
      .map(([, attributes, value]) => [/quantity="(\w+)"/.exec(attributes)[1], plain(value)]));
  }
  for (const [, name, body] of xml.matchAll(/<string-array name="(\w+)">([\s\S]*?)<\/string-array>/g)) {
    all[name] = items(body).map(([, , value]) => plain(value));
  }
  return all;
}

function found(text, pattern, what) {
  const match = pattern.exec(text);
  if (!match) {
    throw new Error(`sync-web: could not find ${what} in the Android code. Update sync-web.js.`);
  }
  return match[1];
}

const number = (file, pattern, what) => Number(found(java(file), pattern, what).replace(/_/g, ''));

const assets = path.join(android, 'assets', 'birdnet');
const models = ['sound_model.tflite', 'location_model.tflite', 'photo_model.tflite'];

/** Changes when a model changes, so that phones download it again. */
const modelVersion = models.reduce((hash, name) => hash.update(
  fs.readFileSync(path.join(assets, name))), crypto.createHash('sha1')).digest('hex').slice(0, 8);

function colors(folder) {
  const xml = read(path.join(android, 'res', folder, 'colors.xml'));
  return [...xml.matchAll(/<color name="(\w+)">(#\w+)<\/color>/g)]
    .map(([, name, value]) => `--${name.replace(/_/g, '-')}: ${value};`).join(' ');
}

const GAME = 'data/game/Game.java';
const EXPLORE = 'data/game/Explore.java';
const tasks = [...found(java(GAME), /enum Task \{([^;]+);/, 'the goals').matchAll(/([A-Z_]+)\((\d+)\)/g)]
  .map(([, name, need]) => ({ name, need: Number(need) }));

/** One of the app's own drawings (a "vector" in res/drawable) as SVG. */
function drawing(name) {
  const xml = read(path.join(android, 'res', 'drawable', `${name}.xml`));
  const value = (text, key) => new RegExp(`android:${key}="([^"]*)"`).exec(text)?.[1];
  // Android writes #AARRGGBB. White from the phone's own colours means: tinted later.
  const colour = (code) => (!code || code === '#00000000' ? 'none'
    : code.startsWith('#') ? `#${code.slice(-6)}` : 'currentColor');
  const paths = [...xml.matchAll(/<path([^>]*)\/>/g)].map(([, p]) => `<path d="${value(p, 'pathData')}"`
    + ` fill="${colour(value(p, 'fillColor'))}"`
    + (value(p, 'fillType') === 'evenOdd' ? ' fill-rule="evenodd"' : '')
    + (value(p, 'strokeColor') ? ` stroke="${colour(value(p, 'strokeColor'))}" stroke-linecap="round"`
      + ` stroke-width="${value(p, 'strokeWidth')}"` : '') + '/>').join('');
  const size = `0 0 ${value(xml, 'viewportWidth')} ${value(xml, 'viewportHeight')}`;
  const move = value(xml, 'translateX');
  return `<svg viewBox="${size}">${move
    ? `<g transform="translate(${move} ${value(xml, 'translateY')})">${paths}</g>` : paths}</svg>`;
}

const shared = {
  sensitive: [...found(java('data/PublicPlace.java'), /SENSITIVE = Set\.of\(([\s\S]*?)\);/,
    'the sensitive birds').matchAll(/"(\w+)"/g)].map((m) => m[1]),
  badges: [...java('data/badges/Badge.java').matchAll(/^\s+[A-Z_]+\(Of\.(\w+), (\d+)\)[,;]/gm)]
    .map(([, of, need]) => ({ of, need: Number(need) })),
  game: {
    points: { newKind: number(GAME, /NEW_KIND = (\d+)/, 'NEW_KIND'),
      seenAgain: number(GAME, /SEEN_AGAIN = (\d+)/, 'SEEN_AGAIN'),
      newPlace: number(GAME, /NEW_PLACE = (\d+)/, 'NEW_PLACE'),
      goal: number(GAME, /GOAL = (\d+)/, 'GOAL') },
    levelStep: number(GAME, /LEVEL_STEP = (\d+)/, 'LEVEL_STEP'),
    stageLevels: found(java(GAME), /STAGE_LEVELS = \{([\d, ]+)\}/, 'STAGE_LEVELS').split(',').map(Number),
    tasks,
    thirdTasks: [...found(java(GAME), /THIRD =\s*\{([^}]+)\}/, 'the third goals').matchAll(/Task\.(\w+)/g)]
      .map(([, name]) => tasks.findIndex((task) => task.name === name)),
    exploreDays: number(EXPLORE, /DAYS = (\d+)/, 'DAYS'),
    exploreMost: number(EXPLORE, /MOST = (\d+)/, 'MOST'),
    exploreSpread: Number(found(java(EXPLORE), /SPREAD = ([\d.]+)/, 'SPREAD')),
    common: Number(found(java('ml/LocalBirds.java'), /COMMON = ([\d.]+)f/, 'COMMON')),
  },
  maxWindows: number('ui/DetectViewModel.java', /MAX_WINDOWS = (\d+)/, 'MAX_WINDOWS'),
  guessesToShow: number('ui/DetectViewModel.java', /GUESSES_TO_SHOW = (\d+)/, 'GUESSES_TO_SHOW'),
  weakestGuess: Number(found(java('ml/GuessCollector.java'), /WEAKEST = ([\d.]+)f/, 'WEAKEST')),
  livesHere: Number(found(java('ml/LocationFilter.java'), /LIVES_HERE = ([\d.]+)f/, 'LIVES_HERE')),
  defaultRadiusKm: number('data/AppPreferences.java', /getInt\(RADIUS, (\d+)\)/, 'the radius'),
  defaultThreshold: number('data/AppPreferences.java', /getInt\(THRESHOLD, (\d+)\)/, 'the threshold'),
  mostAlerts: number('background/NearbyBirds.java', /MOST_ALERTS = (\d+)/, 'MOST_ALERTS'),
  listeningPauseMs: number('background/ListeningRules.java', /PAUSE_MILLIS = ([\d_]+)/, 'the pause'),
  leastSureToSave: Number(found(java('background/ListeningRules.java'), /LEAST_SURE_TO_SAVE = ([\d.]+)f/,
    'LEAST_SURE_TO_SAVE')),
  newestShared: number('data/remote/SharedSightings.java', /NEWEST = (\d+)/, 'NEWEST'),
  reportsToHide: number('data/remote/SharedSightings.java', /REPORTS_TO_HIDE = (\d+)/, 'REPORTS_TO_HIDE'),
  modelVersion,
};

const banner = '// Made by sync-web.js from the Android app. Do not edit: run "npm run sync-web".\n';
keep('generated/shared.js', `${banner}export default ${JSON.stringify(shared, null, 2)};\n`);
keep('generated/strings.js', `${banner}export default ${JSON.stringify(
  { en: strings('values'), he: strings('values-iw') }, null, 2)};\n`);

keep('generated/drawings.js', `${banner}export default ${JSON.stringify(Object.fromEntries(
  ['stage_1', 'stage_2', 'stage_3', 'stage_4', 'stage_5', 'ic_bird', 'ic_check', 'ic_sun']
    .map((name) => [name.replace('ic_', ''), drawing(name)])), null, 2)};\n`);

keep('generated/colors.css', `/* Made by sync-web.js from colors.xml. */
:root { ${colors('values')} }
@media (prefers-color-scheme: dark) { :root { ${colors('values-night')} } }
`);

keep('species.txt', read(path.join(assets, 'species.txt')));
keep('photo_species.txt', read(path.join(assets, 'photo_species.txt')));
keep('facts.txt', read(path.join(android, 'assets', 'facts', 'facts.txt')));
keep('routes.txt', read(path.join(assets, 'routes.txt')));
for (const model of models) {
  copy(path.join(assets, model), `models/${model}`);
}

// Ask online and eBird work only when the Android app was built with Cloud Functions.
const local = path.join(root, 'local.properties');
const properties = fs.existsSync(local) ? read(local) : '';
const functions = /^FIREBASE_FUNCTIONS\s*=\s*true\s*$/m.test(properties);
const databaseUrl = /^FIREBASE_DATABASE_URL\s*=\s*(\S+)\s*$/m.exec(properties)?.[1] ?? '';
if (!check) {
  fs.mkdirSync(path.join(web, 'vendor'), { recursive: true });
  fs.writeFileSync(path.join(web, 'vendor', 'settings.js'), `export default ${JSON.stringify({ functions, databaseUrl })};\n`);
}

// Libraries, taken from node_modules so that the page loads nothing from other people's servers.
const modules = path.join(__dirname, 'node_modules');
copy(path.join(modules, '@litertjs', 'core', 'dist', 'index.js'), 'vendor/litert/index.js');
copy(path.join(modules, '@litertjs', 'wasm-utils', 'dist', 'index.js'), 'vendor/litert/wasm-utils.js');
copy(path.join(modules, '@litertjs', 'core', 'wasm'), 'vendor/litert/wasm');
copy(path.join(modules, 'leaflet', 'dist'), 'vendor/leaflet');
copy(path.join(modules, 'leaflet.markercluster', 'dist'), 'vendor/markercluster');

if (stale.length) {
  console.error(`Out of date: ${stale.join(', ')}. Run "npm run sync-web".`);
  process.exit(1);
}
