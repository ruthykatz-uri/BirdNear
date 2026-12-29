// Every text comes from the Android app (generated/strings.js). Only what has to differ on an iPhone
// is written here. When one of these keys changes in strings.xml, look at it here too.
import strings from './generated/strings.js';
import { prefs } from './store.js';

const WEB = {
  en: {
    listening_text: 'Point the phone at the bird and stay quiet. Tap to stop.',
    location_text: 'Your location is saved with each sighting, and it helps rule out birds that don’t live in your area. It is used only while the page is open.',
    notifications_text: 'Get an alert when a bird is reported near you, while BirdNear is open. You can turn alerts off at any time.',
    notifications_button: 'Turn on alerts',
    always_listen_started: 'Listening while BirdNear stays open on the screen. Stop it here.',
    listening_stopped_battery: 'BirdNear left the screen.',
    delete_sighting_text: 'It is removed from this iPhone with its sound or photo. If you shared it with this account, it is removed for everyone too.',
    sign_in_failed: 'Could not sign in. Try again, in Safari.',
    camera_needed: 'You can also choose a picture from the gallery.',
    alerts_open_only: 'On iPhone, alerts arrive while BirdNear is open.',
    getting_ready: 'Getting ready… The first time this downloads about 45 MB.',
    install: 'To keep BirdNear like an app: in Safari tap Share, then “Add to Home Screen”.',
    about_text: 'BirdNear is free and has no ads.\n\nBird sounds are identified by the BirdNET 2.4 models of the K. Lisa Yang Center for Conservation Bioacoustics (Cornell Lab of Ornithology) and Chemnitz University of Technology, licensed CC BY-NC-SA 4.0.\n\nPhotos are identified by a model of Google trained on iNaturalist pictures, licensed Apache 2.0.\n\nBird texts come from Wikipedia (CC BY-SA 4.0). Each picture and sound shows its author and licence.\n\nThe map is from OpenStreetMap, drawn with Leaflet.',
    privacy_text: 'What BirdNear does with your data\n\nSound and photos are identified on your iPhone. Nothing is sent anywhere unless you choose to.\n\nSaved sightings, with their sound, photo and place, stay on your iPhone, in the browser. Removing the website data removes them.\n\nIf you turn on sharing, each new sighting is posted for all users: the bird, the time, your first name, and a place rounded to about 1 km (10 km for rare birds). Its sound and photo are not shared at the moment.\n\nAlerts are worked out on your iPhone, while BirdNear is open. Your place is not sent for them.\n\nThe bird pages are loaded from Wikipedia, and the map from OpenStreetMap.\n\nYou can delete your shared sightings in BirdNear. To delete your account and everything you shared, use "Delete my account" in the settings.',
  },
  he: {
    location_text: 'המיקום נשמר עם כל תצפית, ועוזר לפסול ציפורים שלא חיות באזור. הוא בשימוש רק כשהדף פתוח.',
    notifications_button: 'הפעלת התראות',
    notifications_text: 'קבלו התראה כשמדווחים על ציפור בסביבה, בזמן ש-BirdNear פתוח. אפשר לכבות בכל זמן.',
    always_listen_started: 'מקשיבים כל עוד BirdNear פתוח על המסך. אפשר לעצור כאן.',
    listening_stopped_battery: 'BirdNear ירד מהמסך.',
    delete_sighting_text: 'התצפית נמחקת מה-iPhone הזה עם הקול או התמונה. אם שיתפתם אותה מהחשבון הזה, היא נמחקת אצל כולם.',
    sign_in_failed: 'ההתחברות לא הצליחה. נסו שוב, ב-Safari.',
    camera_needed: 'אפשר גם לבחור תמונה מהגלריה.',
    alerts_open_only: 'ב-iPhone התראות מגיעות בזמן ש-BirdNear פתוח.',
    getting_ready: 'מתכוננים… בפעם הראשונה יורדים כ-45 MB.',
    install: 'כדי לשמור את BirdNear כמו אפליקציה: ב-Safari לחצו על שיתוף ואז "הוסף למסך הבית".',
    about_text: 'BirdNear חינמית וללא פרסומות.\n\nקולות ציפורים מזוהים במודלים BirdNET 2.4 של K. Lisa Yang Center for Conservation Bioacoustics (Cornell Lab of Ornithology) ואוניברסיטת חמניץ, ברישיון CC BY-NC-SA 4.0.\n\nתמונות מזוהות במודל של Google שאומן על תמונות iNaturalist, ברישיון Apache 2.0.\n\nהטקסטים על הציפורים מוויקיפדיה (CC BY-SA 4.0). לכל תמונה וקול מוצגים היוצר והרישיון.\n\nהמפה מ-OpenStreetMap, מוצגת בעזרת Leaflet.',
    privacy_text: 'מה BirdNear עושה עם המידע שלכם\n\nקולות ותמונות מזוהים ב-iPhone. שום דבר לא נשלח בלי שבחרתם.\n\nתצפיות שמורות, עם הקול, התמונה והמקום, נשארות ב-iPhone, בדפדפן. מחיקת נתוני האתר מוחקת אותן.\n\nאם מפעילים שיתוף, כל תצפית חדשה מתפרסמת לכל המשתמשים: הציפור, השעה, השם הפרטי ומקום מעוגל לכקילומטר (10 ק"מ לציפורים נדירות). הקול והתמונה אינם משותפים כרגע.\n\nההתראות מחושבות ב-iPhone, בזמן ש-BirdNear פתוח. המקום שלכם לא נשלח בשבילן.\n\nדפי הציפורים נטענים מוויקיפדיה, והמפה מ-OpenStreetMap.\n\nאפשר למחוק תצפיות ששיתפתם. למחיקת החשבון וכל מה ששיתפתם, בחרו "מחיקת החשבון" בהגדרות.',
  },
};

export const language = () => prefs.language
  || (navigator.language.startsWith('he') || navigator.language.startsWith('iw') ? 'he' : 'en');

/** Android's "%1$s", "%2$d", "%1$.1f" and "%%". */
export function format(text, args) {
  return text.replace(/%(?:(\d+)\$)?(?:\.(\d+))?([sdf%])/g, (all, at, digits, kind) => {
    if (kind === '%') {
      return '%';
    }
    const value = args[at ? at - 1 : 0];
    return kind === 'f' ? Number(value).toFixed(digits ?? 6) : String(value);
  });
}

const raw = (key) => {
  const now = language();
  return WEB[now][key] ?? strings[now][key] ?? WEB.en[key] ?? strings.en[key] ?? key;
};

export function t(key, ...args) {
  const value = raw(key);
  return Array.isArray(value) ? value : format(value, args);
}

/** A plural. As on Android, the count only chooses the form: repeat it to show it. */
export function q(key, count, ...args) {
  const forms = raw(key);
  const form = forms[new Intl.PluralRules(language()).select(count)] ?? forms.other;
  return format(form, args.length ? args : [count]);
}

export const birdName = (bird) => (language() === 'he' && bird.he) || bird.en || bird.scientific;
