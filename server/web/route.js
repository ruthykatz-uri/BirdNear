// RouteFragment: a map with the usual yearly route of one kind of bird.
import { prefs } from './store.js';
import { north, south, stopIn } from './core.js';
import { findFacts, routeText, monthName, regionName } from './facts.js';
import { t } from './texts.js';
import { el, message } from './ui.js';

export function routeScreen(root, { code }) {
  const L = window.L;
  let map;
  let gone = false;

  (async () => {
    const facts = await findFacts(code, prefs.lastPlace);
    if (gone || !facts) {
      return;
    }
    const now = new Date().getMonth() + 1;
    const box = el('div', { class: 'route-map', dir: 'ltr' });
    root.append(el('p', { class: 'lines' }, routeText(facts, now)),
      el('p', { class: 'note' }, t('route_note')), box);
    if (!facts.route.length) {
      return;
    }
    if (!navigator.onLine) {
      message(t('map_no_internet'));
    }
    map = L.map(box, { zoomControl: false, maxZoom: 19 });
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
    }).addTo(map);
    // Next to the first month, also when the route crosses the edge of the map in the Pacific.
    const known = facts.route.filter(Boolean);
    const position = ({ lat, lng }) => [lat, lng + 360 * Math.round((known[0].lng - lng) / 360)];
    const points = known.map(position);
    // Back to January: the year is a circle.
    const line = L.polyline([...points, points[0]], {
      color: getComputedStyle(document.documentElement).getPropertyValue('--primary').trim(),
      weight: 4, dashArray: '10 8',
    }).addTo(map);
    const here = stopIn(facts, now);
    for (const stop of new Set([north(facts), south(facts), here].filter(Boolean))) {
      const name = monthName(stop.month);
      L.marker(position(stop), { title: name, zIndexOffset: stop === here ? 1000 : 0,
        icon: L.divIcon({ className: `pin ${stop === here ? 'orange' : ''}`, iconSize: [22, 22] }) })
        .bindPopup(el('div', {}, el('strong', {}, name), el('br'), regionName(stop))).addTo(map);
    }
    map.fitBounds(line.getBounds(), { padding: [40, 40] });
  })();

  return () => {
    gone = true;
    map?.remove();
  };
}
