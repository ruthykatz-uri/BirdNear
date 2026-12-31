// BirdInfoFragment: one bird's picture, names, food, usual route, text and song.
import * as store from './store.js';
import { loadSpecies } from './species.js';
import * as wiki from './wiki.js';
import { findFacts, kindText, foodText, routeText } from './facts.js';
import { go } from './router.js';
import { t, q, birdName, language } from './texts.js';
import { el, icon, button, message, play, stopPlaying, changed } from './ui.js';

/** iPhones older than iOS 18.4 cannot play Ogg sounds. Wikimedia keeps an MP3 copy of each. */
export function playable(url) {
  const match = /^(.*\/wikipedia\/commons)\/(\w\/\w\w)\/([^/?]+\.(?:ogg|oga|flac))/i.exec(url);
  return match ? `${match[1]}/transcoded/${match[2]}/${match[3]}/${match[3]}.mp3` : url;
}

/** CommonsPage.java: where a picture or sound of Wikimedia Commons shows its author and licence. */
export function commonsPage(url) {
  const match = /\/wikipedia\/commons\/(?:(?:thumb|transcoded)\/)?\w\/\w\w\/([^/?]+)/.exec(url);
  return match ? `https://commons.wikimedia.org/wiki/File:${match[1]}` : null;
}

function credit(text, url) {
  const page = commonsPage(url);
  return el('p', { class: 'note' }, page
    ? el('a', { href: page, target: '_blank', rel: 'noopener' }, text) : text);
}

export function birdScreen(root, { code }) {
  let gone = false;

  (async () => {
    const { byCode } = await loadSpecies();
    const bird = byCode.get(code);
    if (!bird) {
      root.replaceChildren(el('p', {}, t('no_text')));
      return;
    }
    const count = (await store.sightings()).filter((s) => s.speciesCode === code).length;
    let [info, facts] = await Promise.all([wiki.saved(bird),
      findFacts(code, store.prefs.lastPlace).catch((error) => console.warn(error))]);
    let inAlerts = Boolean(await store.one('alerts', code));

    let load;
    const draw = (loading, offline) => {
      if (gone) {
        return;
      }
      const hebrew = language() === 'he';
      const full = { ...bird, he: bird.he || info.nameHe || '' };
      const name = birdName(full);
      const other = hebrew ? full.en : full.he;
      const text = (hebrew && info.textHe) || info.textEn;
      const alertButton = button(t(inAlerts ? 'in_alerts' : 'add_alert'), async () => {
        inAlerts = !inAlerts;
        await (inAlerts ? store.recordAlert(full, null, null, 0) : store.drop('alerts', code));
        alertButton.textContent = t(inAlerts ? 'in_alerts' : 'add_alert');
        changed();
      }, 'tonal');
      root.replaceChildren(...[
        info.imageUrl && el('img', { class: 'photo', src: info.imageUrl, alt: t('photo_of', name) }),
        info.imageUrl && credit(t('picture_by', info.imageCredit), info.imageUrl),
        el('h2', {}, name),
        other && other !== name && el('p', {}, other),
        el('p', { class: 'note' }, el('em', { dir: 'ltr' }, bird.scientific)),
        count > 0 && el('p', {}, q('your_sightings', count)),
        ...(facts ? factsSection(facts, code) : []),
        alertButton,
        button(t('share'), () => share(name, bird.scientific), 'tonal'),
        info.soundUrl && button([icon('play'), ' ', t('play_song')],
          () => play(playable(info.soundUrl))),
        info.soundUrl && credit(t('sound_by', info.soundCredit), info.soundUrl),
        el('p', { class: 'lines', dir: 'auto' },
          text || t(offline ? 'text_offline' : loading ? 'loading' : 'no_text')),
        offline && !text && button(t('try_again'), () => load(), 'tonal'),
        text && el('p', { class: 'note' }, t('text_credit')),
      ].filter(Boolean));
    };

    if (!wiki.needsFetching(info)) {
      draw(false, false);
      return;
    }
    load = async () => {
      draw(true, false);
      try {
        info = await wiki.fetchInfo(bird);
        draw(false, false);
      } catch (error) {
        console.info('Wikipedia is not reachable', error);
        draw(false, true);
      }
    };
    await load();
  })();

  return () => {
    gone = true;
    stopPlaying();
  };
}

/** BirdInfoFragment.showFacts */
function factsSection(facts, code) {
  const known = facts.route.length > 0;
  return [
    el('h3', {}, kindText(facts)),
    el('p', {}, foodText(facts)),
    el('h3', {}, t('route_title')),
    el('p', { class: 'lines' }, routeText(facts, new Date().getMonth() + 1)),
    known && el('p', { class: 'note' }, t('route_note')),
    known && button([icon('map'), ' ', t('route_button')], () => go('route', { code }), 'tonal'),
  ];
}

async function share(name, scientific) {
  const text = t('share_text', name, scientific);
  try {
    if (navigator.share) {
      await navigator.share({ text });
    } else {
      await navigator.clipboard.writeText(text);
      message(text);
    }
  } catch (error) {
    console.info(error); // The user closed the list.
  }
}
