// WikipediaClient.java and SpeciesRepository.java: what Wikipedia says about a bird, kept a month.
import { one, put } from './store.js';

const MONTH = 30 * 24 * 60 * 60 * 1000;

/** @returns null for a page that does not exist. */
async function json(url) {
  const answer = await fetch(url);
  if (answer.status === 404) {
    return null;
  }
  if (!answer.ok) {
    throw new Error(`Wikipedia answered ${answer.status}`);
  }
  return answer.json();
}

const rest = (language, kind, title) => `https://${language}.wikipedia.org/api/rest_v1/page/${kind}/`
  + encodeURIComponent(title.replaceAll(' ', '_'));
const api = (query) => 'https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2'
  + `&redirects=1&origin=*&${query}`;
const firstPage = (answer) => answer?.query?.pages?.[0];

/** The name of the file inside a picture's address. */
export function fileName(url) {
  const parts = url.split('?')[0].split('/');
  return decodeURIComponent(parts.includes('thumb') ? parts.at(-2) : parts.at(-1));
}

/** The address, author and licence of a picture or a sound. */
async function fileInfo(title) {
  const answer = await json(api(
    `prop=imageinfo&iiprop=url%7Cextmetadata&titles=${encodeURIComponent(title)}`));
  return firstPage(answer)?.imageinfo?.[0] ?? null;
}

/** For example "Jane Doe, CC BY-SA 4.0, Wikimedia Commons". */
function credit(info) {
  const about = info?.extmetadata;
  const parts = ['Artist', 'LicenseShortName'].map((key) => String(about?.[key]?.value ?? '')
    .replace(/<[^>]*>/g, '').replaceAll('&amp;', '&').replace(/\s+/g, ' ').trim()).filter(Boolean);
  return [...parts, 'Wikimedia Commons'].join(', ');
}

async function find(scientificName) {
  const summary = await json(rest('en', 'summary', scientificName));
  if (!summary) {
    return null;
  }
  const page = { textEn: summary.extract?.trim() || null, partial: false };
  const title = summary.title || scientificName;
  if (summary.thumbnail && summary.originalimage) {
    try {
      page.imageCredit = credit(await fileInfo(`File:${fileName(summary.originalimage.source)}`));
      // A picture is never shown without saying who made it.
      page.imageUrl = summary.thumbnail.source;
    } catch {
      page.partial = true;
    }
  }
  try {
    const links = firstPage(await json(
      api(`prop=langlinks&lllang=he&titles=${encodeURIComponent(title)}`)))?.langlinks;
    if (links?.length) {
      page.nameHe = links[0].title;
      page.textHe = (await json(rest('he', 'summary', page.nameHe)))?.extract?.trim() || null;
    }
  } catch {
    page.partial = true;
  }
  try {
    for (const item of (await json(rest('en', 'media-list', title)))?.items ?? []) {
      if (item.type === 'audio') {
        const info = await fileInfo(item.title);
        if (info) {
          page.soundUrl = info.url;
          page.soundCredit = credit(info);
          break;
        }
      }
    }
  } catch {
    page.partial = true;
  }
  return page;
}

export async function saved(bird) {
  return (await one('birds', bird.code)) ?? { code: bird.code, fetchedAt: 0 };
}

export const needsFetching = (info) => Date.now() - info.fetchedAt > MONTH;

/** Asks Wikipedia and keeps the answer. A part that failed does not erase what was saved before. */
export async function fetchInfo(bird) {
  const info = await saved(bird);
  const page = await find(bird.scientific);
  if (page) {
    info.textEn = page.textEn;
    if (!page.partial || page.textHe) {
      info.textHe = page.textHe;
    }
    if (!page.partial || page.imageUrl) {
      info.imageUrl = page.imageUrl;
      info.imageCredit = page.imageCredit;
    }
    if (!page.partial || page.soundUrl) {
      info.soundUrl = page.soundUrl;
      info.soundCredit = page.soundCredit;
    }
    // Wikipedia adds "(bird)" to some titles, which is not part of the name.
    info.nameHe ??= page.nameHe?.replace(/\s*\(.*\)/g, '');
  }
  info.fetchedAt = page?.partial ? 0 : Date.now();
  await put('birds', info);
  return info;
}
