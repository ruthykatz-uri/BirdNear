// GameFragment, RewardDialog and SafetyNotice of the Android app. The rules are in game.js.
import shared from './generated/shared.js';
import * as store from './store.js';
import { prefs } from './store.js';
import { loadSpecies } from './species.js';
import { knowsPlaces, placeChances } from './ml.js';
import { play, dayOf, badgeHave, isEarned, localBirds, POINTS } from './game.js';
import { t, q, birdName } from './texts.js';
import { el, icon, button, dialog, message, watch, companion } from './ui.js';
import { nameOf } from './sightings.js';
import { go, tab } from './router.js';

const BIRDS_TO_FIND = 8;
const TASK_ICONS = { NEW_PLACE: 'map', TWO_BY_SOUND: 'mic' };
const BADGES = { KINDS: ['bird', 'badge_kinds'], PLACES: ['map', 'badge_places'],
  DAYS: ['sun', 'badge_days'] };

/** GameLook.name */
const badgeName = ({ of, need }) => (need === 1 ? t('badge_first') : t(BADGES[of][1], need));
const next = (state) => t('game_next', state.toNextLevel, state.level + 1);
const bar = (state) => el('progress', { max: 100, value: state.percent, 'aria-hidden': 'true' });

/** SafetyNotice: how to play without getting hurt and without disturbing birds. Shown once. */
export function safetyNotice(read = () => {}) {
  if (prefs.safetyShown) {
    read();
    return;
  }
  const close = dialog(el('div', { class: 'box' }, el('h2', {}, t('safety_title')),
    el('p', {}, t('safety_text')),
    el('div', { class: 'row end' }, button(t('got_it'), () => {
      prefs.safetyShown = true;
      close();
      read();
    }, 'link'))), { must: true });
}

/** RewardDialog, or one line for a bird that only brought a few points. */
export function celebrate(bird, reward) {
  if (!reward.isNewKind && !reward.isNewLevel && !reward.badges.length && !reward.goals.length) {
    message(reward.points > 0 ? t('saved_points', reward.points) : t('saved'));
    return;
  }
  const { after } = reward;
  const parts = [reward.isNewKind && [t('reward_new_kind'), POINTS.newKind],
    reward.isNewPlace && [t('reward_new_place'), POINTS.newPlace],
    ...reward.goals.map((goal) => [t('goals')[goal.index], POINTS.goal])].filter(Boolean);
  // What is left is a kind the user had already.
  const rest = reward.points - parts.reduce((sum, [, points]) => sum + points, 0);
  if (rest > 0) {
    parts.unshift([t('reward_again'), rest]);
  }
  const lines = parts.map(([what, points]) => t('reward_line', what, points));
  if (reward.isNewKind && reward.isNewLevel) {
    lines.push(t('reward_level', after.level));
  }
  lines.push(...reward.badges.map((badge) => t('badge_earned', badgeName(badge))));
  const close = dialog(el('div', { class: 'box reward' }, companion(after),
    el('h3', {}, reward.isNewKind ? t('reward_new')
      : reward.isNewLevel ? t('reward_level', after.level)
        : t(reward.badges.length ? 'reward_badge' : 'reward_goal')),
    el('h2', {}, birdName(bird)), el('p', {}, lines.join('\n')), bar(after),
    el('small', {}, t('recent_line', t('game_level', after.level), next(after))),
    el('div', { class: 'row end' }, button(t('reward_meet'), () => {
      close();
      go('bird', { code: bird.code });
    }, 'link'), button(t('reward_ok'), () => close(), 'link'))));
}

function explain() {
  const close = dialog(el('div', { class: 'box' }, el('h2', {}, t('how_it_works')),
    el('p', {}, t('how_it_works_text', POINTS.newKind, POINTS.seenAgain, POINTS.newPlace, POINTS.goal)),
    el('h3', {}, t('safety_title')), el('p', {}, t('safety_text')),
    el('div', { class: 'row end' }, button(t('got_it'), () => close(), 'link'))));
}

/** For which place and day the birds of the area were worked out, and which they are. */
let area = { key: '', birds: null };

/** The birds that usually live around the user now, the most common first. */
async function findLocalBirds(place) {
  const key = [Math.round(place.lat * 10), Math.round(place.lng * 10), dayOf(Date.now())].join();
  if (area.key !== key) {
    const { lines } = await loadSpecies();
    area = { key, birds: localBirds(lines, await placeChances(place.lat, place.lng)) };
  }
  return area.birds;
}

/** The last tab: the level, today's goals, birds to look for around here, badges, the collection. */
export function gameScreen(root) {
  let urls = [];
  let gone = false;
  const top = el('div');
  const goals = el('div');
  const findNote = el('p', { class: 'note' }, t('find_note'));
  const findRow = el('div', { class: 'tofind' });
  const badges = el('div', { class: 'badges' });
  const collectionNote = el('p', { class: 'note' });
  const cards = el('div', { class: 'collection' });
  root.append(top, el('h2', {}, t('goals_title')), goals, el('h2', {}, t('find_title')), findNote, findRow,
    el('h2', {}, t('badges_title')), badges, button(t('how_it_works'), explain, 'tonal'),
    el('p', { class: 'note' }, t('safety_short')),
    el('h2', {}, t('collection_title')), collectionNote, cards);

  const showTop = (state) => {
    top.replaceChildren(el('div', { class: 'card level' }, companion(state), el('div', { class: 'grow' },
      el('h2', {}, t('game_level', state.level)),
      el('div', {}, t('recent_line', t('stages')[state.stage], t('game_points', state.points))),
      bar(state), el('small', {}, next(state)))));
    // Every goal begins with listening or taking a photo, so a tap goes there.
    goals.replaceChildren(...state.goals.map((goal) => el(goal.done ? 'div' : 'button',
      goal.done ? { class: 'row goal' } : { type: 'button', class: 'row goal', onclick: () => tab('detect') },
      el('span', { class: 'round' }, icon(goal.done ? 'check' : TASK_ICONS[goal.name] ?? 'bird')),
      el('div', { class: 'grow' }, t('goals')[goal.index],
        el('small', {}, goal.done ? t('goal_done')
          : goal.name === 'NEW_PLACE' && !prefs.lastPlace ? t('goal_needs_place')
            : t('some_of', goal.have, goal.need))),
      el('strong', { dir: 'ltr' }, t('plus_points', POINTS.goal)))),
    state.goalsDone === state.goals.length ? el('p', { class: 'note' }, t('goals_all_done')) : '');
    badges.replaceChildren(...shared.badges.map((badge) => {
      const have = badgeHave(badge, state);
      const earned = isEarned(badge, state);
      const label = badgeName(badge);
      return el('div', { class: `badge ${earned ? 'earned' : ''}`, role: 'img',
        'aria-label': earned ? t('badge_earned', label) : t('badge_locked', label, have, badge.need) },
      el('span', { class: 'medal' }, icon(BADGES[badge.of][0])), el('span', {}, label),
      !earned && el('small', {}, t('some_of', have, badge.need)));
    }));
  };

  const showBirdsToFind = async (kinds, download) => {
    if (!prefs.lastPlace) {
      findNote.textContent = t('find_need_place');
      return;
    }
    if (!area.birds && !download && !await knowsPlaces()) {
      // The list needs a file of 14 MB, which nobody should have to pay for without asking.
      findNote.textContent = t('find_download');
      findRow.replaceChildren(button(t('find_download_button'), async (event) => {
        event.target.disabled = true;
        event.target.textContent = t('find_downloading');
        await showBirdsToFind(kinds, true);
      }, 'tonal'));
      return;
    }
    let birds;
    try {
      birds = await findLocalBirds(prefs.lastPlace);
    } catch (error) {
      console.warn(error);
      findNote.textContent = t('find_failed');
      findRow.replaceChildren();
      return;
    }
    const missing = birds.filter((bird) => !kinds.has(bird.code)).slice(0, BIRDS_TO_FIND);
    findNote.textContent = t(missing.length ? 'find_note' : 'find_all');
    findRow.replaceChildren(...missing.map((bird) => el('button', { type: 'button', class: 'card',
      onclick: () => go('bird', { code: bird.code }) }, icon('bird'), el('span', {}, birdName(bird)))));
  };

  /** BirdCardAdapter: the user's own photo comes first, then the picture of the bird's page. */
  const showCollection = async (sightings) => {
    const pictures = new Map((await store.all('birds')).map((bird) => [bird.code, bird.imageUrl]));
    if (gone) {
      return;
    }
    urls.forEach((url) => URL.revokeObjectURL(url));
    urls = [];
    const species = new Map();
    for (const s of sightings) { // Newest first, so the last one seen is the first find.
      const entry = species.get(s.speciesCode) ?? { times: 0, photo: null };
      species.set(s.speciesCode, { s, times: entry.times + 1, photo: entry.photo ?? s.photo,
        firstSeen: s.timestamp });
    }
    let missing = false;
    let borrowed = false;
    cards.replaceChildren(...[...species.values()].sort((a, b) => b.firstSeen - a.firstSeen)
      .map(({ s, times, photo }) => {
        let source = pictures.get(s.speciesCode);
        if (photo) {
          source = URL.createObjectURL(photo);
          urls.push(source);
        }
        missing ||= !source;
        borrowed ||= Boolean(source && !photo);
        return el('button', { type: 'button', class: 'card', onclick: () => go('bird', { code: s.speciesCode }) },
          source ? el('img', { src: source, alt: '', loading: 'lazy' })
            : el('span', { class: 'nopicture' }, icon('bird')),
          el('strong', {}, nameOf(s)),
          el('small', { dir: 'ltr', 'aria-label': q('sighting_count', times) }, t('times', times)));
      }));
    collectionNote.textContent = !species.size ? t('collection_empty')
      : [`${q('species_count', species.size)}.`,
        // Pictures from Wikipedia need the name of who made them. The bird's page has it.
        borrowed && t('collection_credit'), missing && t('collection_note')].filter(Boolean).join(' ');
  };

  const draw = async () => {
    const sightings = await store.sightings();
    if (gone) {
      return;
    }
    const state = play(sightings, dayOf(Date.now()));
    showTop(state);
    await showCollection(sightings);
    await showBirdsToFind(state.kinds, false);
  };
  draw();
  safetyNotice();
  const unwatch = watch(draw);
  return () => {
    gone = true;
    unwatch();
    urls.forEach((url) => URL.revokeObjectURL(url));
  };
}
