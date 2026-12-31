// Small building blocks for the screens, and the state they share.
import drawings from './generated/drawings.js';
import { t, language } from './texts.js';

/** el('button', { class: 'x', onclick }, 'text', child) */
export function el(tag, attributes = {}, ...children) {
  const element = document.createElement(tag);
  for (const [name, value] of Object.entries(attributes)) {
    if (name.startsWith('on')) {
      element.addEventListener(name.slice(2), value);
    } else if (name === 'html') {
      element.innerHTML = value; // Only for the icons below, never for text from outside.
    } else if (value !== false && value != null) {
      element.setAttribute(name, value === true ? '' : value);
    }
  }
  element.append(...children.flat().filter((child) => child != null && child !== false));
  return element;
}

const PATHS = {
  mic: 'M12 14a3 3 0 0 0 3-3V5a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3zm5-3a5 5 0 0 1-10 0H5a7 7 0 0 0 6 6.9V21h2v-3.1A7 7 0 0 0 19 11z',
  stop: 'M6 6h12v12H6z',
  map: 'M20.5 3 15 5.1 9 3 3.5 4.9V21L9 18.9l6 2.1 5.500-1.9zM15 19l-6-2.1V5l6 2.100z',
  list: 'M4 5h2v2H4zm4 0h12v2H8zM4 11h2v2H4zm4 0h12v2H8zM4 17h2v2H4zm4 0h12v2H8z',
  trophy: 'M19 5h-2V3H7v2H5a2 2 0 0 0-2 2v1a5 5 0 0 0 4.4 4.9A5 5 0 0 0 11 15.900V19H7v2h10v-2h-4v-3.100a5 5 0 0 0 3.600-3A5 5 0 0 0 21 8V7a2 2 0 0 0-2-2zM5 8V7h2v3.800A3 3 0 0 1 5 8zm14 0a3 3 0 0 1-2 2.800V7h2z',
  settings: 'M19.4 13a7.6 7.6 0 0 0 0-2l2.1-1.600-2-3.500-2.500 1a7 7 0 0 0-1.700-1L15 3H9l-.400 2.900a7 7 0 0 0-1.700 1l-2.500-1-2 3.500L4.600 11a7.6 7.6 0 0 0 0 2l-2.100 1.600 2 3.500 2.500-1a7 7 0 0 0 1.700 1L9 21h6l.400-2.900a7 7 0 0 0 1.700-1l2.500 1 2-3.500zM12 15.500a3.500 3.500 0 1 1 0-7 3.500 3.500 0 0 1 0 7z',
  camera: 'M9 4 7.200 6H4a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-3.200L15 4zm3 13a4.500 4.500 0 1 1 0-9 4.500 4.500 0 0 1 0 9z',
  bell: 'M12 22a2 2 0 0 0 2-2h-4a2 2 0 0 0 2 2zm6-6v-5c0-3.100-1.600-5.600-4.500-6.300V4a1.500 1.500 0 0 0-3 0v.700C7.600 5.400 6 7.900 6 11v5l-2 2v1h16v-1z',
  play: 'M8 5v14l11-7z',
  share: 'M18 16.080c-0.760 0-1.440 0.300-1.960 0.770L8.910 12.700c0.050-0.230 0.090-0.460 0.090-0.700s-0.040-0.470-0.090-0.700l7.050-4.110C16.500 7.690 17.210 8 18 8c1.660 0 3-1.340 3-3s-1.340-3-3-3-3 1.340-3 3c0 0.240 0.040 0.470 0.090 0.700L8.040 9.810C7.500 9.310 6.790 9 6 9c-1.660 0-3 1.340-3 3s1.340 3 3 3c0.790 0 1.500-0.310 2.040-0.810l7.120 4.160c-0.050 0.210-0.080 0.430-0.080 0.650 0 1.610 1.310 2.920 2.920 2.920s2.920-1.310 2.920-2.920-1.310-2.920-2.920-2.920z',
  info: 'M11 7h2v2h-2zm0 4h2v6h-2zm1-9a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm0 18a8 8 0 1 1 0-16 8 8 0 0 1 0 16z',
  delete: 'M6 19a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V7H6zM19 4h-3.500l-1-1h-5l-1 1H5v2h14z',
  back: 'M20 11H7.800l5.600-5.600L12 4l-8 8 8 8 1.400-1.400L7.800 13H20z',
  locate: 'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zm8.900 3A9 9 0 0 0 13 3.100V1h-2v2.100A9 9 0 0 0 3.100 11H1v2h2.100a9 9 0 0 0 7.900 7.900V23h2v-2.100a9 9 0 0 0 7.900-7.900H23v-2zM12 19a7 7 0 1 1 0-14 7 7 0 0 1 0 14z',
  edit: 'M3 17.200V21h3.800L17.800 9.900l-3.700-3.700zM20.700 7a1 1 0 0 0 0-1.400l-2.300-2.300a1 1 0 0 0-1.400 0l-1.800 1.800 3.700 3.700z',
};

export const icon = (name) => el('span', {
  class: 'icon', 'aria-hidden': 'true',
  html: drawings[name] ?? `<svg viewBox="0 0 24 24"><path d="${PATHS[name]}"/></svg>`,
});

/** GameLook.companion: the bird that grows with the level. */
export const companion = ({ stage }) => el('span', { class: 'companion', 'aria-hidden': 'true',
  html: drawings[`stage_${stage + 1}`] });

export const button = (label, onclick, style = '') =>
  el('button', { type: 'button', class: style, onclick }, label);

export const iconButton = (name, label, onclick, style = '') => el('button',
  { type: 'button', class: `round ${style}`, 'aria-label': label, title: label, onclick }, icon(name));

export const emptyState = (title, text) =>
  el('div', { class: 'empty' }, el('h2', {}, title), text && el('p', {}, text));

let messageTimer;
/** The Android app's "Snackbar": a short message at the bottom. */
export function message(text, { action, label, forever = false } = {}) {
  const bar = document.getElementById('message');
  clearTimeout(messageTimer);
  bar.replaceChildren(el('span', {}, text), action ? button(label, () => {
    bar.hidden = true;
    action();
  }, 'link') : '');
  // Above an open panel, which covers the rest of the page.
  (document.querySelector('dialog[open]') ?? document.body).append(bar);
  bar.hidden = false;
  if (!forever) {
    messageTimer = setTimeout(() => {
      bar.hidden = true;
    }, 4000);
  }
}

/**
 * A dialog or a panel from the bottom.
 * @param must true if only its own buttons close it
 * @returns a function that closes it
 */
export function dialog(content, { sheet = false, must = false, closed } = {}) {
  const box = el('dialog', { class: sheet ? 'sheet' : '' }, content);
  box.addEventListener('close', () => {
    const bar = box.querySelector('#message');
    if (bar) {
      document.body.append(bar);
    }
    box.remove();
    closed?.();
  });
  // A tap outside closes it.
  box.addEventListener('click', (event) => event.target === box && !must && box.close());
  box.addEventListener('cancel', (event) => must && event.preventDefault());
  document.body.append(box);
  box.showModal();
  box.scrollTop = 0; // A long text would open at its end, where the first button is.
  return () => box.close();
}

/** A question with an "OK" and a "Cancel". The action runs straight from the tap, as Safari needs. */
export function confirmBox(title, text, label, action, closed) {
  const close = dialog(el('div', { class: 'box' }, el('h2', {}, title), el('p', {}, text),
    el('div', { class: 'row end' },
      button(language() === 'he' ? 'ביטול' : 'Cancel', () => close(), 'link'),
      button(label, () => {
        action();
        close();
      }, 'link'))), { closed });
}

export function choices(title, items, chosen) {
  const close = dialog(el('div', { class: 'box' }, el('h2', {}, title),
    items.map((item, i) => button(item, () => {
      close();
      chosen(i);
    }, 'plain'))));
}

const audio = new Audio();
/** @param source an address or a Blob. Call it from a tap. */
export function play(source) {
  stopPlaying();
  audio.src = typeof source === 'string' ? source : URL.createObjectURL(source);
  audio.play().catch((error) => {
    console.warn(error);
    message(t('action_failed'));
  });
}
export function stopPlaying() {
  audio.pause();
  if (audio.src.startsWith('blob:')) {
    URL.revokeObjectURL(audio.src);
  }
  audio.removeAttribute('src');
}
export const isPlaying = () => !audio.paused;

export const dateTime = (time) =>
  new Date(time).toLocaleString(language(), { dateStyle: 'medium', timeStyle: 'short' });

/** "5 minutes ago" */
export function ago(time) {
  const minutes = Math.round((time - Date.now()) / 60000);
  const format = new Intl.RelativeTimeFormat(language(), { numeric: 'auto' });
  if (Math.abs(minutes) < 60) {
    return format.format(minutes, 'minute');
  }
  const hours = Math.round(minutes / 60);
  return Math.abs(hours) < 24 ? format.format(hours, 'hour')
    : format.format(Math.round(hours / 24), 'day');
}

/** What all screens share. Screens call watch() to hear about changes. */
export const state = { user: null, online: false, everyone: [] };
const watchers = new Set();
export function watch(action) {
  watchers.add(action);
  return () => watchers.delete(action);
}
export const changed = () => watchers.forEach((action) => action());

/** With Google. Everybody else has an anonymous account. */
export const signedIn = () => Boolean(state.user && !state.user.anonymous);
