// AlertsFragment, SightingsFragment, SightingDetails and LifeListFragment of the Android app.
import shared from './generated/shared.js';
import * as backend from './backend.js';
import * as store from './store.js';
import { prefs } from './store.js';
import { filterShared, fromOthers, matches } from './core.js';
import { distanceKm } from './sighting.js';
import { deleteSighting } from './sharing.js';
import { t, q, birdName, language } from './texts.js';
import { el, icon, button, iconButton, emptyState, message, dialog, confirmBox, choices, play,
  stopPlaying, dateTime, ago, state, watch, changed, signedIn } from './ui.js';
import { go } from './router.js';

export const nameOf = (s) =>
  birdName({ en: s.nameEn, he: s.nameHe, scientific: s.scientificName });

let nearbyOnly = false;

/** The Alerts tab: the birds that other users shared, newest first. New ones appear by themselves. */
export function alertsScreen(root) {
  const chips = [t('filter_world'), t('alert_radius', prefs.radius)].map((label, i) =>
    button(label, () => {
      nearbyOnly = i === 1;
      draw();
    }, 'chip'));
  const list = el('div');
  root.append(el('div', { class: 'chips' }, chips), list);

  const draw = () => {
    chips.forEach((chip, i) => chip.setAttribute('aria-pressed', nearbyOnly === (i === 1)));
    const place = prefs.lastPlace;
    // Shared places are rounded to about 1 km, so metres would promise too much.
    const distance = (s) => {
      const km = distanceKm(place, s);
      return km < 1 ? t('alert_radius', 1) : t('km_away', km);
    };
    const alerts = nearbyOnly && !place ? [] : fromOthers(state.everyone, state.user?.uid,
      { reported: prefs.reported, blocked: prefs.blocked, near: nearbyOnly ? place : null,
        radiusKm: prefs.radius });
    list.replaceChildren(...(alerts.length ? alerts.map((s) => el('div',
      { class: 'card', onclick: () => sharedDetails(s) },
      el('span', { class: 'round' }, icon(s.source === 'PHOTO' ? 'camera' : 'mic')),
      el('div', { class: 'grow' }, el('strong', {}, nameOf(s)),
        el('small', { dir: 'ltr' }, s.scientificName),
        // The clock of the other phone may be a little ahead, which would read "in 2 minutes".
        el('small', {}, [ago(Math.min(s.timestamp, Date.now())), s.userName, place && s.lat != null && distance(s)]
          .filter(Boolean).join(' · '))),
      el('span', {}, new Intl.NumberFormat(language(), { style: 'percent' })
        .format(s.confidence))))
      : [emptyState(t('others_empty_title'), t(!state.online ? 'online_not_set_up'
        : !navigator.onLine ? 'no_internet' : nearbyOnly && !place ? 'need_place' : 'others_empty_text'))]));
  };
  draw();
  const unwatch = watch(draw);
  return () => {
    unwatch();
    stopPlaying();
  };
}

let chosenTab = 0;

export function sightingsScreen(root) {
  let urls = [];
  let own = [];
  const search = el('input', { type: 'search', placeholder: t('search_hint'),
    'aria-label': t('search_hint'), autocomplete: 'off', oninput: () => draw() });
  const tabs = ['tab_mine', 'tab_near', 'tab_world'].map((key, i) => button(t(key), () => {
    chosenTab = i;
    draw();
  }, 'segment'));
  const list = el('div');
  root.append(el('div', { class: 'row segments' }, tabs), search, list);

  const ownRow = (s) => {
    const photo = s.photo && URL.createObjectURL(s.photo);
    if (photo) {
      urls.push(photo);
    }
    const source = { SOUND: ['mic', 'source_sound'], PHOTO: ['camera', 'source_photo'],
      MANUAL: ['edit', 'source_manual'] }[s.source];
    const where = s.lat == null ? '' : ` · \u2066${s.lat.toFixed(3)},\u00A0${s.lng.toFixed(3)}\u2069`;
    return el('div', { class: 'card', onclick: () => go('bird', { code: s.speciesCode }) },
      photo ? el('img', { class: 'thumb', src: photo, alt: t(source[1]) })
        : s.sound ? iconButton('play', t('play_sound'), (event) => {
          event.stopPropagation();
          play(s.sound);
        }) : el('span', { class: 'round', title: t(source[1]) }, icon(source[0])),
      el('div', { class: 'grow' }, el('strong', {}, nameOf(s)),
        el('small', { dir: 'ltr' }, s.scientificName),
        el('small', {}, dateTime(s.timestamp) + where)),
      s.source !== 'MANUAL' && el('span', {}, new Intl.NumberFormat(language(), { style: 'percent' })
        .format(s.confidence)),
      iconButton('delete', t('delete'), (event) => {
        event.stopPropagation();
        confirmBox(t('delete_sighting'), t('delete_sighting_text'), t('delete'),
          () => deleteSighting(s));
      }, 'quiet'));
  };

  const draw = () => {
    urls.forEach((url) => URL.revokeObjectURL(url));
    urls = [];
    tabs.forEach((tab, i) => tab.setAttribute('aria-pressed', i === chosenTab));
    let rows;
    let title = 'sightings_empty_title';
    let text = 'sightings_empty_text';
    if (chosenTab === 0) {
      const wanted = search.value.trim().toLowerCase();
      rows = own.filter((s) => matches(wanted, s.nameEn, s.nameHe, s.scientificName)).map(ownRow);
    } else {
      const place = prefs.lastPlace;
      const nearOnly = chosenTab === 1;
      rows = (nearOnly && !place ? [] : filterShared(state.everyone, { reported: prefs.reported,
        blocked: prefs.blocked, near: nearOnly ? place : null, radiusKm: prefs.radius,
        search: search.value }))
        .map((s) => el('div', { class: 'card', onclick: () => sharedDetails(s) },
          el('div', { class: 'grow' }, el('strong', {}, nameOf(s)),
            el('small', {}, [dateTime(s.timestamp), s.userName].filter(Boolean).join(' · ')))));
      title = 'shared_empty_title';
      text = !state.online ? 'online_not_set_up'
        : nearOnly && !place ? 'need_place' : 'shared_empty_text';
    }
    if (!rows.length && search.value.trim()) {
      title = 'no_match';
    }
    list.replaceChildren(...(rows.length ? rows : [emptyState(t(title), t(text))]));
  };

  const load = async () => {
    own = await store.sightings();
    draw();
  };
  load();
  const unwatch = watch(load);
  return () => {
    unwatch();
    stopPlaying();
    urls.forEach((url) => URL.revokeObjectURL(url));
  };
}

/** The panel with one shared sighting. */
export function sharedDetails(sighting) {
  const mine = state.user?.uid === sighting.userId;
  const media = el('div');
  const details = [dateTime(sighting.timestamp),
    sighting.userName && t('seen_by', sighting.userName),
    sighting.lat != null && t('about_here', sighting.lat, sighting.lng)].filter(Boolean);
  const report = () => {
    if (!signedIn()) {
      message(t('sign_in_to_report'));
      return;
    }
    const reasons = ['wrong', 'abusive', 'sensitive'];
    choices(t('report_title'), t('report_reasons'), (i) =>
      backend.report(sighting.id, state.user.uid, reasons[i]).then(() => {
        prefs.reported = [...prefs.reported, sighting.id];
        reportButton.hidden = true;
        message(t('report_sent'));
        changed();
      }, () => message(t('action_failed'))));
  };
  const reportButton = button(t('report'), report, 'tonal');
  const close = dialog(el('div', { class: 'box' },
    el('h2', {}, nameOf(sighting)),
    el('p', { class: 'lines' }, details.join('\n')),
    media,
    button(t('about_short'), () => {
      close();
      go('bird', { code: sighting.speciesCode });
    }),
    mine ? button(t('delete_post'), () => backend.remove(sighting.id)
      .then(() => close(), () => message(t('action_failed'))), 'tonal')
      : [reportButton, button(t('block_user'), () => {
        prefs.blocked = [...prefs.blocked, sighting.userId];
        close();
        changed();
      }, 'tonal')]), { sheet: true });
  const show = (path, tag, attributes) => path && backend.fileUrl(path)
    .then((src) => media.append(el(tag, { ...attributes, src })), (error) => console.warn(error));
  show(sighting.photoUrl, 'img', { class: 'photo', alt: '' });
  show(sighting.audioUrl, 'audio', { controls: true });
}

export function lifeListScreen(root) {
  const draw = async () => {
    const species = new Map();
    for (const s of await store.sightings()) { // Newest first, so the last one seen is the first find.
      const entry = species.get(s.speciesCode) ?? { times: 0 };
      species.set(s.speciesCode, Object.assign(entry, { s, firstSeen: s.timestamp,
        times: entry.times + 1 }));
    }
    if (!species.size) {
      root.replaceChildren(emptyState(t('life_list_empty_title'), t('life_list_empty_text')));
      return;
    }
    const badges = shared.badges.map((count) => {
      const label = count === 1 ? t('badge_first') : t('badge_species', count);
      const earned = species.size >= count;
      return el('span', { class: `chip ${earned ? 'earned' : 'locked'}`,
        'aria-label': t(earned ? 'badge_earned' : 'badge_locked', label) },
      earned && icon('trophy'), label);
    });
    root.replaceChildren(el('h2', {}, q('species_count', species.size)),
      el('div', { class: 'chips' }, badges),
      ...[...species.values()].sort((a, b) => b.firstSeen - a.firstSeen).map((entry) => el('div',
        { class: 'card', onclick: () => go('bird', { code: entry.s.speciesCode }) },
        el('div', { class: 'grow' }, el('strong', {}, nameOf(entry.s)),
          el('small', {}, q('first_seen', entry.times, new Date(entry.firstSeen)
            .toLocaleDateString(language(), { dateStyle: 'medium' }), entry.times))))));
  };
  draw();
  return watch(draw);
}
