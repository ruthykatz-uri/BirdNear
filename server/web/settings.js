// SettingsFragment, TextFragment and the welcome screens of the Android app.
import settings from './vendor/settings.js';
import * as backend from './backend.js';
import { prefs } from './store.js';
import { findPlace } from './place.js';
import { checkNearby } from './alerts.js';
import { shareAgain, sharePending } from './sharing.js';
import { t } from './texts.js';
import { el, icon, button, message, confirmBox, dialog, state, watch, changed, signedIn } from './ui.js';
import { go, show } from './router.js';

async function alertsOn() {
  prefs.alerts = true;
  await findPlace();
  checkNearby();
}

function showRules(closed) {
  const close = dialog(el('div', { class: 'box' }, el('h2', {}, t('rules_title')),
    el('p', {}, t('rules_text')),
    el('div', { class: 'row end' }, button('OK', () => close(), 'link'))), { closed });
}

/**
 * ShareNotice: says what is shared, and asks for "I agree" once. From then on every saved bird is
 * shared by itself. The welcome screens have a page with the same text.
 * @param answered runs after "I agree" or "Not now"
 */
export function shareNotice(answered) {
  const answer = (agreed) => () => {
    prefs.share = agreed;
    close();
    answered();
  };
  const close = dialog(el('div', { class: 'box' }, el('h2', {}, t('share_notice_title')),
    el('p', { class: 'lines' }, t('share_notice_text')),
    el('div', { class: 'row end' },
      button(t('rules_title'), () => {
        close();
        showRules(() => shareNotice(answered));
      }, 'link'),
      button(t('not_now'), answer(false), 'link'),
      button(t('rules_agree'), answer(true), 'link'))), { must: true });
}

export function settingsScreen(root) {
  const openText = (title, text) => () => go('text', { title, text });

  const draw = () => {
    const user = signedIn() ? state.user : null;
    const sign = button(t(user ? 'sign_out' : 'sign_in'), () => {
      sign.disabled = true;
      let action;
      if (user) {
        action = backend.signOut();
      } else {
        action = backend.signIn((ids) => {
          state.user = backend.currentUser();
          shareAgain(ids);
        });
      }
      action.then(() => {
        state.user = backend.currentUser();
        changed();
      }, (error) => {
        console.warn(error);
        sign.disabled = false;
        message(t('sign_in_failed'));
      });
    });

    const share = el('input', { type: 'checkbox', role: 'switch', checked: prefs.share,
      onchange: () => {
        if (!share.checked) {
          prefs.share = false;
          return;
        }
        // Sharing starts only after the user read what is shared and agreed to it.
        share.checked = false;
        shareNotice(() => {
          share.checked = prefs.share;
          sharePending();
        });
      } });

    const remove = button(t('delete_account'), () => confirmBox(t('delete_account'),
      t('delete_account_question'), t('delete_account'), () => {
        // Nothing new may be posted while the old posts are being deleted.
        const wasSharing = prefs.share;
        prefs.share = false;
        backend.deleteAccount(settings.functions).then(() => {
          prefs.alerts = false;
          state.user = backend.currentUser();
          message(t('account_deleted'));
          changed();
        }, (error) => {
          console.warn(error);
          prefs.share = wasSharing;
          message(t('account_not_deleted'));
          changed();
        });
      }), 'link');

    const alerts = el('input', { type: 'checkbox', role: 'switch', checked: prefs.alerts,
      onchange: () => {
        if (alerts.checked) {
          alertsOn();
        } else {
          prefs.alerts = false;
        }
      } });

    const slider = (label, value, min, max, step, save) => {
      const text = el('span', {}, t(label, value));
      return el('label', { class: 'field' }, text, el('input', { type: 'range', min, max, step, value,
        oninput: (event) => {
          save(Number(event.target.value));
          text.textContent = t(label, event.target.value);
        } }));
    };

    const hoursLabel = el('p');
    const hours = (value, save) => el('select', { onchange: (event) => {
      save(Number(event.target.value) % 24);
      showHours();
    } }, Array.from({ length: 25 }, (_, h) => el('option',
      { value: h, selected: h === value }, `${h}:00`)));
    const showHours = () => {
      hoursLabel.textContent = prefs.from === prefs.to ? t('hours_all_day')
        : t('hours_between', prefs.from, prefs.to);
    };
    showHours();

    const languages = [['', 'language_system'], ['en', 'language_english'], ['he', 'language_hebrew']];
    const unblock = button(t('unblock_all'), () => {
      prefs.blocked = [];
      unblock.disabled = true;
      changed();
    }, 'tonal');
    unblock.disabled = !prefs.blocked.length;

    root.replaceChildren(...[
      !state.online && el('p', { class: 'card' }, t('online_not_set_up')),
      state.online && el('section', {},
        el('h3', {}, t('account_title')),
        el('p', {}, user ? t('signed_in_as', user.name || user.email) : t('signed_out')),
        sign,
        el('label', { class: 'switch' }, t('share_switch'), share),
        el('p', { class: 'note' }, t('share_note')),
        remove,
        button(t('rules_title'), openText('rules_title', 'rules_text'), 'link')),
      el('section', {},
        el('h3', {}, t('alerts_title')),
        el('label', { class: 'switch' }, t('alerts_switch'), alerts),
        el('p', { class: 'note' }, t('alerts_open_only')),
        slider('alert_radius', prefs.radius, 1, 50, 1, (v) => {
          prefs.radius = v;
        })),
      el('section', {},
        el('h3', {}, t('identify_title')),
        slider('threshold', prefs.threshold, 20, 90, 5, (v) => {
          prefs.threshold = v;
        })),
      el('section', {},
        el('h3', {}, t('always_listen')), hoursLabel,
        el('div', { class: 'row', dir: 'ltr' },
          hours(prefs.from, (h) => {
            prefs.from = h;
          }), hours(prefs.to || 24, (h) => {
            prefs.to = h;
          }))),
      el('section', {},
        el('h3', {}, t('language_title')),
        el('div', { class: 'chips' }, languages.map(([code, label]) => el('button',
          { type: 'button', class: 'chip', 'aria-pressed': String(prefs.language === code),
            onclick: () => {
              prefs.language = code;
              show();
            } }, t(label))))),
      el('section', {},
        el('h3', {}, t('more_title')),
        unblock,
        button(t('privacy_title'), openText('privacy_title', 'privacy_text'), 'tonal'),
        button(t('about_title'), openText('about_title', 'about_text'), 'tonal'),
        el('p', { class: 'note' }, t('install'))),
    ].filter(Boolean));
  };
  draw();
  let was = `${state.online} ${state.user?.uid} ${state.user?.anonymous}`;
  // Only when the account changed, so that a slider is not redrawn under the finger.
  return watch(() => {
    const now = `${state.online} ${state.user?.uid} ${state.user?.anonymous}`;
    if (now !== was) {
      was = now;
      draw();
    }
  });
}

export function textScreen(root, { title, text }) {
  root.append(el('h2', {}, t(title)), el('p', { class: 'lines' }, t(text)));
}

/** The welcome screens of the first launch. */
export function welcome(done) {
  const pages = [
    ['mic', 'welcome_sound'], ['camera', 'welcome_photo'], ['map', 'welcome_map'],
    ['share', 'share_notice', () => {
      prefs.share = true;
    }, () => {
      prefs.share = false;
    }],
    ['mic', 'microphone', async () => {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      stream.getTracks().forEach((track) => track.stop());
    }],
    // The iPhone's own camera asks for itself, so there is no camera page.
    ['locate', 'location', findPlace],
    ['info', 'notifications', alertsOn],
  ];
  const root = document.getElementById('welcome');
  const firstQuestion = pages.findIndex((page) => page[2]);
  const draw = (i) => {
    if (i >= pages.length) {
      prefs.onboardingDone = true;
      root.hidden = true;
      done();
      return;
    }
    const [name, key, ask, refuse] = pages[i];
    const sharing = key === 'share_notice';
    root.replaceChildren(el('progress', { max: pages.length, value: i + 1 }),
      el('div', { class: 'middle' }, key === 'welcome_sound'
        // The same bird as on the first welcome page of the Android app.
        ? el('img', { class: 'bird', src: 'icon-180.png', alt: '' })
        : el('span', { class: 'big' }, icon(name)),
        el('h2', {}, t(`${key}_title`)), el('p', { class: 'lines' }, t(`${key}_text`)),
        sharing && button(t('rules_title'), () => showRules(), 'link')),
      button(t(sharing ? 'rules_agree' : ask ? `${key}_button` : 'next'), async () => {
        try {
          await ask?.();
        } catch (error) {
          console.warn(error); // Yes or no, we go on.
        }
        draw(i + 1);
      }),
      button(t(ask ? 'not_now' : 'skip'), () => {
        refuse?.();
        draw(ask ? i + 1 : firstQuestion);
      }, 'link'));
  };
  root.hidden = false;
  draw(0);
}
