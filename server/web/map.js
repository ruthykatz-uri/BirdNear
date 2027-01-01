// MapFragment, with OpenStreetMap (drawn by Leaflet) where Android has Google Maps.
import * as store from './store.js';
import { prefs } from './store.js';
import { filterShared, followedBirds, fromOthers, lastSpotted, DAY } from './core.js';
import { explore, pinPlace, placeOf, cornersOf, POINTS } from './game.js';
import { safetyNotice } from './gamescreen.js';
import { distanceKm } from './sighting.js';
import { findPlace } from './place.js';
import { loadSpecies } from './species.js';
import { t, birdName } from './texts.js';
import { el, button, iconButton, dateTime, ago, state, watch, message } from './ui.js';
import { go } from './router.js';
import { sharedDetails, nameOf } from './sightings.js';

const chosen = { source: 'explore', days: 30 };
/** Wide enough to show where a walk could go. */
const WALK_ZOOM = 14;
/** So far the user must have moved to take the game's map along. */
const MOVED_KM = 1;
const SOURCES = [['explore', 'filter_explore'], ['alerts', 'filter_alerts'],
  ['mine', 'filter_mine'], ['nearby', 'filter_nearby'], ['world', 'filter_world']];
let askedForLocation = false;

export function mapScreen(root) {
  const L = window.L;
  const box = el('div', { class: 'map', dir: 'ltr' });
  const chips = (items, key) => el('div', { class: 'chips' }, items.map(([value, label]) =>
    button(t(label), () => {
      chosen[key] = value;
      update(true);
    }, 'chip')));
  const sources = chips(SOURCES, 'source');
  const times = chips([[30, 'filter_month'], [7, 'filter_week'], [1, 'filter_day']], 'days');
  const legend = el('small', { class: 'legend' }, t('explore_legend'));
  const cards = el('div', { class: 'cards' });
  const locate = iconButton('locate', t('my_location'), () => showMyLocation(true), 'locate');
  root.append(box, el('div', { class: 'filters' }, sources, times, legend),
    el('div', { class: 'bottom' }, locate, cards));

  if (!navigator.onLine) {
    message(t('map_no_internet'));
  }

  const map = L.map(box, { zoomControl: false, maxZoom: 19 }).setView([31.8, 35], 7);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
  }).addTo(map);
  map.attributionControl.setPosition('topright');
  const squares = L.layerGroup().addTo(map);
  const pins = L.markerClusterGroup();
  map.addLayer(pins);
  let here = prefs.lastPlace;
  let dot = null;
  let cameraPlaced = false;
  let own = [];
  let alerts = [];
  let pages = [];
  let gone = false;
  const markers = new Map();

  const pin = (lat, lng, name, when, alert, open) => {
    const marker = L.marker([lat, lng], { title: name, icon: L.divIcon({
      className: `pin ${alert ? 'orange' : ''}`, iconSize: [22, 22] }) });
    // Built from elements, so a name can never become part of the page's code.
    marker.bindPopup(el('button', { type: 'button', class: 'plain', onclick: open },
      el('strong', {}, name), el('small', {}, when)));
    return marker;
  };

  async function update(moveMap) {
    const { byCode } = await loadSpecies();
    if (gone) {
      return;
    }
    for (const [row, key] of [[sources, 'source'], [times, 'days']]) {
      const values = key === 'source' ? SOURCES.map(([name]) => name) : [30, 7, 1];
      [...row.children].forEach((chip, i) =>
        chip.setAttribute('aria-pressed', values[i] === chosen[key]));
    }
    const myAlerts = chosen.source === 'alerts';
    const exploring = chosen.source === 'explore';
    const followed = followedBirds(myAlerts ? alerts : [], byCode, pages);
    // "My alerts" always shows the last place of each bird, however old. The game has its own time.
    times.hidden = myAlerts || exploring;
    legend.hidden = !exploring;
    drawSquares(exploring);
    const since = Date.now() - chosen.days * DAY;
    const filter = { reported: prefs.reported, blocked: prefs.blocked, radiusKm: prefs.radius };
    pins.clearLayers();
    markers.clear();
    const shown = [];
    const add = (lat, lng, ...rest) => {
      const marker = pin(lat, lng, ...rest);
      shown.push(marker);
      pins.addLayer(marker);
      return marker;
    };
    let spots = [];
    let nearby = [];
    if (exploring) {
      nearby = here ? explore(fromOthers(state.everyone, state.user?.uid, { ...filter, near: here }),
        new Set(own.map((s) => s.speciesCode)), here, Date.now()) : [];
      for (const { sighting, isNew } of nearby) {
        markers.set(sighting.speciesCode, add(...pinPlace(sighting), nameOf(sighting),
          t('explore_area', dateTime(sighting.timestamp)), isNew, () => sharedDetails(sighting)));
      }
    } else if (myAlerts) {
      spots = lastSpotted(alerts, own,
        filterShared(state.everyone, filter).filter((s) => !s.hidden));
      for (const spot of spots.filter((s) => s.lat != null)) {
        const code = spot.bird.speciesCode;
        markers.set(code, add(spot.lat, spot.lng, birdName(followed.get(code)),
          spot.seenAt ? dateTime(spot.seenAt) : '', true, () => go('bird', { code })));
      }
    } else if (chosen.source === 'mine') {
      for (const s of own.filter((o) => o.lat != null && o.timestamp >= since)) {
        add(s.lat, s.lng, nameOf(s), dateTime(s.timestamp), false,
          () => go('bird', { code: s.speciesCode }));
      }
    } else if (chosen.source === 'world' || prefs.lastPlace) {
      const near = chosen.source === 'nearby' ? prefs.lastPlace : null;
      for (const s of filterShared(state.everyone, { ...filter, since, near })) {
        if (s.lat != null) {
          add(s.lat, s.lng, nameOf(s), dateTime(s.timestamp), false, () => sharedDetails(s));
        }
      }
    }
    if (exploring) {
      drawNearby(nearby);
    } else {
      drawCards(spots, followed, myAlerts);
    }

    if (exploring && here) {
      if (moveMap || !cameraPlaced) {
        cameraPlaced = true;
        map.setView([here.lat, here.lng], WALK_ZOOM);
      }
    } else if (shown.length && (moveMap || !cameraPlaced)) {
      cameraPlaced = true;
      const bounds = L.latLngBounds(shown.map((m) => m.getLatLng()));
      if (myAlerts && here) {
        bounds.extend([here.lat, here.lng]);
      }
      const beside = matchMedia('(orientation: landscape) and (max-height: 500px)').matches;
      const cardsLeft = document.documentElement.dir === 'rtl';
      map.fitBounds(bounds, beside ? { maxZoom: 15, paddingTopLeft: [cardsLeft ? 290 : 30, 60],
        paddingBottomRight: [cardsLeft ? 30 : 290, 20] }
        : { maxZoom: 15, paddingTopLeft: [30, 110], paddingBottomRight: [30, 150] });
    }
  }

  /** Colours every square of about 1 km where the user has found a bird. */
  function drawSquares(visible) {
    squares.clearLayers();
    const places = new Set(visible ? own.filter((s) => s.lat != null && s.lng != null)
      .map((s) => placeOf(s.lat, s.lng)) : []);
    for (const place of places) {
      squares.addLayer(L.rectangle(cornersOf(place), { className: 'explored', interactive: false }));
    }
  }

  /** Moves the map to the bird of a card, and opens the label of its marker. */
  function focus(place, zoom, code) {
    map.flyTo(place, zoom);
    map.once('moveend', () => {
      const marker = markers.get(code);
      marker && pins.zoomToShowLayer(marker, () => marker.openPopup());
    });
  }

  /**
   * ExploreCardAdapter: birds that other people heard around here. There is no "Directions" button on
   * purpose: the place is only a rough one, and could be somebody's garden.
   */
  function drawNearby(nearby) {
    if (!nearby.length) {
      cards.replaceChildren(el('p', { class: 'card' }, t(!navigator.onLine ? 'no_internet'
        : here ? 'explore_empty' : 'explore_need_place')));
      return;
    }
    cards.replaceChildren(...nearby.map(({ sighting, km, isNew }) => {
      const when = ago(Math.min(sighting.timestamp, Date.now()));
      const code = sighting.speciesCode;
      return el('div', { class: 'card alert', onclick: () => focus(pinPlace(sighting), WALK_ZOOM, code) },
        el('strong', {}, nameOf(sighting)),
        el('small', { class: 'lines' }, [isNew ? t('explore_new', POINTS.newKind) : t('explore_have'),
          km < 1 ? t('explore_close', when) : t('explore_far', Math.round(km), when)].join('\n')),
        el('div', { class: 'row' }, button(t('about_short'), (event) => {
          event.stopPropagation();
          go('bird', { code });
        }, 'link')));
    }));
  }

  function drawCards(spots, followed, myAlerts) {
    if (myAlerts && !spots.length) {
      cards.replaceChildren(el('p', { class: 'card' }, t('alerts_empty')));
      return;
    }
    cards.replaceChildren(...spots.map((spot) => {
      const bird = followed.get(spot.bird.speciesCode);
      const lines = [spot.lat == null ? t('not_spotted')
        : spot.seenAt ? t('last_spotted', ago(spot.seenAt)) : t('spotted')];
      if (spot.lat != null && here) {
        const km = distanceKm(here, spot);
        lines.push(km < 1 ? t('metres_away', Math.round(km * 100) * 10) : t('km_away', km));
      }
      const name = birdName(bird);
      return el('div', { class: 'card alert', onclick: () => {
        if (spot.lat != null) {
          focus([spot.lat, spot.lng], 16, bird.code);
        }
      } }, el('strong', {}, name), el('small', { class: 'lines' }, lines.join('\n')),
      el('div', { class: 'row' },
        spot.lat != null && el('a', { class: 'button link', target: '_blank', rel: 'noopener',
          href: `https://maps.apple.com/?ll=${spot.lat},${spot.lng}&q=${encodeURIComponent(name)}`,
          onclick: (event) => event.stopPropagation() }, t('directions')),
        button(t('about_short'), (event) => {
          event.stopPropagation();
          go('bird', { code: bird.code });
        }, 'link')));
    }));
  }

  async function showMyLocation(goThere) {
    const place = await findPlace();
    if (!place || gone) {
      return;
    }
    const moved = !here || distanceKm(here, place) > MOVED_KM;
    here = place;
    dot?.remove();
    dot = L.marker([place.lat, place.lng], { interactive: false,
      icon: L.divIcon({ className: 'here', iconSize: [18, 18] }) }).addTo(map);
    const exploring = chosen.source === 'explore';
    if (goThere || (!cameraPlaced && !pins.getLayers().length) || (exploring && moved)) {
      cameraPlaced = true;
      map.setView([place.lat, place.lng], exploring ? WALK_ZOOM : 15);
      update(false);
    } else {
      update(!cameraPlaced);
    }
  }

  const load = async () => {
    [own, alerts, pages] = await Promise.all([store.sightings(), store.all('alerts'),
      store.all('birds')]);
    await update(false); // New posts must not move the map while the user looks at it.
  };
  // The markers come first, so that the user's place does not move the map away from them.
  // First how to walk safely, and then the question about the place.
  load().then(() => !gone && safetyNotice(() => {
    if (!gone && (!askedForLocation || here)) {
      askedForLocation = true;
      showMyLocation(false);
    }
  }));
  const unwatch = watch(load);

  return () => {
    gone = true;
    unwatch();
    map.remove();
  };
}
