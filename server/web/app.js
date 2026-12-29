import * as backend from './backend.js';
import { buildSighting, distanceKm } from './sighting.js';

const TEXTS = {
  en: {
    other: 'עברית',
    tabReport: 'Report', tabNearby: 'Nearby', tabAbout: 'About',
    reportTitle: 'I saw a bird', birdLabel: 'Which bird?',
    useLocation: 'Use my location', noPlace: 'No place yet.', finding: 'Finding you…',
    havePlace: 'Place found. It is rounded before anyone sees it.',
    placeFailed: 'Could not find your place. Allow location for this page and try again.',
    shareNote: 'Everyone using BirdNear can see this, with your first name. The place is rounded to about 1 km, and more for rare birds.',
    send: 'Share sighting', signIn: 'Sign in with Google to share', signOut: 'Sign out',
    sent: 'Shared. People nearby can now see it.', sendFailed: 'Could not share it. Check your internet and try again.',
    signInFailed: 'Sign-in did not work. Try again, in Safari.',
    nearbyTitle: 'Reported in the last 7 days', empty: 'No sightings here yet', km: 'km away',
    remove: 'Delete', removeAsk: 'Delete this sighting?', report: 'Report',
    reportAsk: 'Report this post as wrong or unsuitable?', reportSent: 'Thank you. The report was sent.',
    failed: 'That did not work. Try again.',
    notSetUp: 'Sharing is not set up yet. Please come back later.',
    aboutTitle: 'About', signedOut: 'You are not signed in. Signing in is needed only to share or report.',
    signedIn: 'Signed in as',
    installTitle: 'Add to your Home Screen',
    install: 'In Safari, tap the Share button, then “Add to Home Screen”.',
    rulesTitle: 'Community rules',
    rules: 'Share only birds you really saw or heard yourself.\nNothing rude, hurtful or commercial.\nDo not disturb birds or nests, and do not play recordings to attract them.\nRespect private property and the law.\nPosts that several users report are hidden.',
    agree: 'Do you agree to the community rules?',
    privacyTitle: 'Privacy',
    privacy: 'Your place is read only when you tap “Use my location”.\nA shared sighting holds the bird, the time, your first name and a rounded place. Everyone using BirdNear can see it.\nSign-in and storage are done by Google Firebase.\nYou can delete your own sightings in the Nearby list.',
  },
  he: {
    other: 'English',
    tabReport: 'דיווח', tabNearby: 'בסביבה', tabAbout: 'אודות',
    reportTitle: 'ראיתי ציפור', birdLabel: 'איזו ציפור?',
    useLocation: 'להשתמש במיקום שלי', noPlace: 'עדיין אין מיקום.', finding: 'מאתר אותך…',
    havePlace: 'המיקום נמצא. הוא מעוגל לפני שמישהו רואה אותו.',
    placeFailed: 'לא הצלחנו למצוא את המיקום. אשרו גישה למיקום ונסו שוב.',
    shareNote: 'כל מי שמשתמש ב-BirdNear יראה את התצפית, עם השם הפרטי שלך. המיקום מעוגל לכקילומטר, ובציפורים נדירות אף יותר.',
    send: 'לשתף תצפית', signIn: 'להתחבר עם Google כדי לשתף', signOut: 'להתנתק',
    sent: 'שותף. אנשים בסביבה יכולים לראות.', sendFailed: 'השיתוף לא הצליח. בדקו את האינטרנט ונסו שוב.',
    signInFailed: 'ההתחברות לא הצליחה. נסו שוב, ב-Safari.',
    nearbyTitle: 'דווחו בשבוע האחרון', empty: 'עדיין אין כאן תצפיות', km: 'ק"מ ממך',
    remove: 'למחוק', removeAsk: 'למחוק את התצפית?', report: 'דיווח',
    reportAsk: 'לדווח שהפרסום שגוי או לא הולם?', reportSent: 'תודה. הדיווח נשלח.',
    failed: 'זה לא הצליח. נסו שוב.',
    notSetUp: 'השיתוף עדיין לא הוגדר. נסו מאוחר יותר.',
    aboutTitle: 'אודות', signedOut: 'אינכם מחוברים. צריך להתחבר רק כדי לשתף או לדווח.',
    signedIn: 'מחוברים בשם',
    installTitle: 'הוספה למסך הבית',
    install: 'ב-Safari לחצו על כפתור השיתוף ואז על "הוסף למסך הבית".',
    rulesTitle: 'כללי הקהילה',
    rules: 'משתפים רק ציפורים שבאמת ראיתם או שמעתם בעצמכם.\nלא תוכן גס, פוגעני או מסחרי.\nלא מפריעים לציפורים או לקנים, ולא משמיעים הקלטות כדי למשוך אותן.\nמכבדים שטח פרטי ואת החוק.\nפוסטים שכמה משתמשים מדווחים עליהם מוסתרים.',
    agree: 'האם אתם מסכימים לכללי הקהילה?',
    privacyTitle: 'פרטיות',
    privacy: 'המיקום נקרא רק כשלוחצים על "להשתמש במיקום שלי".\nתצפית משותפת כוללת את הציפור, השעה, השם הפרטי ומיקום מעוגל. כל משתמשי BirdNear רואים אותה.\nההתחברות והאחסון נעשים ב-Google Firebase.\nאפשר למחוק תצפיות שלכם ברשימה "בסביבה".',
  },
};

const $ = (id) => document.getElementById(id);
const WEEK = 7 * 24 * 60 * 60 * 1000;

let language = localStorage.getItem('language')
  || (navigator.language.startsWith('he') ? 'he' : 'en');
let birds = [];
let chosen = null;
let place = null;
let user = null;
let sightings = [];
let online = false;
let stopWatching = null;
let sending = false;

const t = (key) => TEXTS[language][key];
const birdName = (b) => (language === 'he' && b.he) || b.en || b.scientific;

function say(key) {
  $('status').textContent = key ? t(key) : '';
  $('status').hidden = !key;
}

function draw() {
  document.documentElement.lang = language;
  document.documentElement.dir = language === 'he' ? 'rtl' : 'ltr';
  $('language').textContent = t('other');
  for (const element of document.querySelectorAll('[data-text]')) {
    element.textContent = t(element.dataset.text);
  }
  if (place) {
    $('place').textContent = t('havePlace');
  }
  $('chosen').hidden = !chosen;
  $('chosen').textContent = chosen ? `✓ ${birdName(chosen)} (${chosen.scientific})` : '';
  const account = user && !user.anonymous;
  $('signin').hidden = !online || Boolean(account);
  $('send').hidden = Boolean(online && !account);
  $('send').disabled = sending || !(online && account && chosen && place);
  $('signout').hidden = !account;
  $('who').textContent = account ? `${t('signedIn')} ${user.name || ''}` : t('signedOut');
  drawMatches();
  drawList();
}

function drawMatches() {
  const words = $('search').value.trim().toLowerCase();
  const found = words.length < 2 ? [] : birds.filter((b) =>
    b.en.toLowerCase().includes(words) || b.he.includes(words)
    || b.scientific.toLowerCase().includes(words)).slice(0, 8);
  $('matches').replaceChildren(...found.map((bird) => {
    const item = document.createElement('li');
    item.append(button(birdName(bird), () => {
      chosen = bird;
      $('search').value = '';
      say(null);
      draw();
    }));
    return item;
  }));
}

function button(label, onClick, style) {
  const element = document.createElement('button');
  element.type = 'button';
  element.textContent = label;
  element.className = style || '';
  element.addEventListener('click', onClick);
  return element;
}

function drawList() {
  const shown = sightings.filter((s) => Date.now() - s.timestamp < WEEK);
  $('empty').hidden = shown.length > 0;
  $('list').replaceChildren(...shown.map((s) => {
    const item = document.createElement('li');
    const name = document.createElement('strong');
    name.textContent = birdName({ en: s.nameEn, he: s.nameHe, scientific: s.scientificName });
    const details = document.createElement('small');
    const parts = [new Date(s.timestamp).toLocaleString(language, { dateStyle: 'short', timeStyle: 'short' })];
    if (s.userName) {
      parts.push(s.userName);
    }
    if (place && s.lat != null) {
      parts.push(`${distanceKm(place, s).toFixed(1)} ${t('km')}`);
    }
    details.textContent = parts.join(' · ');
    item.append(name, details);
    if (user && s.userId === user.uid) {
      item.append(button(t('remove'), () => {
        if (confirm(t('removeAsk'))) {
          backend.remove(s.id).catch(() => say('failed'));
        }
      }, 'second'));
    } else if (user && !user.anonymous) {
      item.append(button(t('report'), () => {
        if (confirm(t('reportAsk'))) {
          backend.report(s.id, user.uid, 'wrong').then(() => say('reportSent'), () => say('failed'));
        }
      }, 'second'));
    }
    return item;
  }));
}

function onUser(next) {
  user = next;
  stopWatching?.();
  stopWatching = backend.watchNewest((list) => {
    sightings = list;
    draw();
  }, (error) => {
    console.warn(error);
    say('failed');
  });
  draw();
}

$('search').addEventListener('input', drawMatches);

$('language').addEventListener('click', () => {
  language = language === 'he' ? 'en' : 'he';
  localStorage.setItem('language', language);
  say(null);
  draw();
});

$('locate').addEventListener('click', () => {
  $('place').textContent = t('finding');
  const failed = () => {
    $('place').textContent = t('placeFailed');
  };
  if (!navigator.geolocation) {
    failed();
    return;
  }
  navigator.geolocation.getCurrentPosition((position) => {
    place = { lat: position.coords.latitude, lng: position.coords.longitude };
    draw();
  }, failed, { enableHighAccuracy: true, timeout: 20000 });
});

$('signin').addEventListener('click', () => {
  say(null);
  backend.signIn().catch((error) => {
    console.warn(error);
    say('signInFailed');
  });
});

$('signout').addEventListener('click', () => backend.signOut());

$('send').addEventListener('click', async () => {
  if (!localStorage.getItem('rulesAgreed')) {
    if (!confirm(`${t('rules')}\n\n${t('agree')}`)) {
      return;
    }
    localStorage.setItem('rulesAgreed', 'yes');
  }
  sending = true;
  say(null);
  draw();
  try {
    await backend.post(backend.newId(), buildSighting(chosen, place, user, Date.now()));
    chosen = null;
    say('sent');
  } catch (error) {
    console.warn(error);
    say('sendFailed');
  }
  sending = false;
  draw();
});

for (const tab of document.querySelectorAll('nav button')) {
  tab.addEventListener('click', () => {
    for (const other of document.querySelectorAll('nav button')) {
      other.toggleAttribute('aria-current', false);
      $(`page-${other.dataset.page}`).hidden = other !== tab;
    }
    tab.setAttribute('aria-current', 'page');
    say(null);
  });
}

draw();

const species = await fetch('species.txt').then((answer) => answer.text());
birds = species.split('\n').filter(Boolean).map((line) => {
  const [code, scientific, en = '', he = ''] = line.trim().split('|');
  return { code, scientific, en, he };
});

try {
  online = await backend.start(onUser);
} catch (error) {
  console.warn(error);
}
if (!online) {
  say('notSetUp');
}
draw();
