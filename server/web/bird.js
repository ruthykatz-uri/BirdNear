// BirdInfoFragment: one bird's picture, names, text and song.
import * as store from './store.js';
import { loadSpecies } from './species.js';
import * as wiki from './wiki.js';
import { t, q, birdName, language } from './texts.js';
import { el, icon, button, message, play, stopPlaying, changed } from './ui.js';

/** iPhones older than iOS 18.4 cannot play Ogg sounds. Wikimedia keeps an MP3 copy of each. */
export function playable(url) {
  const match = /^(.*\/wikipedia\/commons)\/(\w\/\w\w)\/([^/?]+\.(?:ogg|oga|flac))/i.exec(url);
  return match ? `${match[1]}/transcoded/${match[2]}/${match[3]}/${match[3]}.mp3` : url;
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
    let info = await wiki.saved(bird);
    let inAlerts = Boolean(await store.one('alerts', code));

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
        info.imageUrl && el('p', { class: 'note' }, t('picture_by', info.imageCredit)),
        el('h2', {}, name),
        other && other !== name && el('p', {}, other),
        el('p', { class: 'note' }, el('em', { dir: 'ltr' }, bird.scientific)),
        count > 0 && el('p', {}, q('your_sightings', count)),
        alertButton,
        button(t('share'), () => share(name, bird.scientific), 'tonal'),
        info.soundUrl && button([icon('play'), ' ', t('play_song')],
          () => play(playable(info.soundUrl))),
        info.soundUrl && el('p', { class: 'note' }, t('sound_by', info.soundCredit)),
        el('p', { class: 'lines', dir: 'auto' },
          text || t(offline ? 'text_offline' : loading ? 'loading' : 'no_text')),
        text && el('p', { class: 'note' }, t('text_credit')),
      ].filter(Boolean));
    };

    if (!wiki.needsFetching(info)) {
      draw(false, false);
      return;
    }
    draw(true, false);
    try {
      info = await wiki.fetchInfo(bird);
      draw(false, false);
    } catch (error) {
      console.info('Wikipedia is not reachable', error);
      draw(false, true);
    }
  })();

  return () => {
    gone = true;
    stopPlaying();
  };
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
