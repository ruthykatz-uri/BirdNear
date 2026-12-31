// BirdFacts and RouteText: whether a bird is a hunter, what it eats, and its usual route over the year.
import { readFacts, north, south, stopIn, direction } from './core.js';
import { t, language } from './texts.js';

const KINDS = { P: 'bird_of_prey', H: 'hunter', N: 'not_bird_of_prey' };

const files = {};
/** The line of a bird in facts.txt or routes.txt. */
async function line(file, code) {
  files[file] ??= fetch(new URL(file, import.meta.url)).then((answer) => {
    if (!answer.ok) {
      throw new Error(`Could not download ${file}`);
    }
    return answer.text();
  });
  // A download that failed is tried again next time.
  files[file].catch(() => delete files[file]);
  return (await files[file]).split('\n').find((text) => text.startsWith(`${code}|`));
}

/** @param place where the user is, as { lat, lng }, or null. Routes differ between parts of the world. */
export async function findFacts(code, place) {
  const facts = await line('facts.txt', code);
  return facts ? readFacts(facts, await line('routes.txt', code), place) : null;
}

export async function isBirdOfPrey(code) {
  return (await line('facts.txt', code))?.split('|')[1] === 'P';
}

export const monthName = (month) =>
  new Date(2026, month - 1, 1).toLocaleString(language(), { month: 'long' });
export const regionName = (stop) => t('regions')[stop.region];
export const kindText = (facts) => t(KINDS[facts.kind]);
export const foodText = (facts) => t('foods')[facts.food];

/** RouteText.route. @param now the current month, from 1 to 12 */
export function routeText(facts, now) {
  const known = facts.route.length > 0;
  const lines = [t(['route_unknown', 'route_stays', 'route_some',
    known ? 'route_most' : 'route_most_unknown'][facts.travel])];
  if (known) {
    for (const stop of [north(facts), south(facts)]) {
      lines.push(t('route_month', monthName(stop.month), regionName(stop)));
    }
    const here = stopIn(facts, now);
    if (here) {
      const way = direction(facts, now);
      lines.push(t(way > 0 ? 'route_now_north' : way < 0 ? 'route_now_south' : 'route_now',
        monthName(now), regionName(here)));
    }
  }
  return lines.join('\n');
}
