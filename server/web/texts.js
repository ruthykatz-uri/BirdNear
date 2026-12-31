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
    always_listen_hint: 'Listens while BirdNear stays open on the screen, and saves the birds it hears.',
    listening_stopped_battery: 'BirdNear left the screen.',
    delete_sighting_text: 'It is removed from this iPhone with its sound or photo. If you shared it with this account, it is removed for everyone too.',
    sign_in_failed: 'Could not sign in. Try again, in Safari.',
    camera_needed: 'You can also choose a picture from the gallery.',
    alerts_open_only: 'On iPhone, alerts arrive while BirdNear is open.',
    getting_ready: 'Getting ready… The first time this downloads about 45 MB.',
    find_download: 'See which birds live near you now. This downloads about 15 MB, once.',
    find_download_button: 'Show the birds',
    find_downloading: 'Downloading…',
    find_failed: 'The birds of your area could not be shown. Check your internet connection.',
    install: 'To keep BirdNear like an app: in Safari tap Share, then “Add to Home Screen”.',
    about_text: 'BirdNear is free and has no ads.\n\nBird sounds are identified by the BirdNET 2.4 models of the K. Lisa Yang Center for Conservation Bioacoustics (Cornell Lab of Ornithology) and Chemnitz University of Technology, licensed CC BY-NC-SA 4.0 (creativecommons.org/licenses/by-nc-sa/4.0).\n\nBirdNear is an independent app. It is not made or endorsed by the BirdNET team, the Cornell Lab of Ornithology or Chemnitz University of Technology.\n\nPhotos are identified by a model of Google trained on iNaturalist pictures, licensed Apache 2.0.\n\nWhat birds eat and whether they travel comes from AVONET (Tobias and others, Ecology Letters 2022, doi.org/10.1111/ele.13898), shortened, licensed CC BY 4.0 (creativecommons.org/licenses/by/4.0). The usual routes are worked out with the BirdNET location model.\n\nBird texts come from Wikipedia (CC BY-SA 4.0). Each picture and sound shows its author and licence.\n\nThe map is from OpenStreetMap, drawn with Leaflet.',
    privacy_text: 'What BirdNear does with your data\n\nBirdNear is made by an independent developer. To contact the developer, use the e-mail address on the page you got the app from.\n\nSound and photos are identified on your iPhone. Nothing is sent anywhere unless you choose to.\n\nSaved sightings, with their sound, photo and place, stay on your iPhone, in the browser. Removing the website data removes them. Your points, level and goals in the game are worked out on your iPhone and are not sent anywhere.\n\nOnce you agree to sharing, each new sighting you save is posted by itself for all users: the bird, the time, and a place rounded to about 1 km (10 km for rare birds). If you signed in with Google, your first name is posted too. You can turn sharing off in the settings. Its sound and photo are not shared at the moment.\n\nAlerts are worked out on your iPhone, while BirdNear is open. Your place is not sent for them.\n\nTo show what others shared, BirdNear gives this iPhone an anonymous ID with Google Firebase. If you sign in with Google, Firebase also keeps your name and e-mail address. The shared data is stored in Europe. Everything is sent encrypted. Other users never see your e-mail address.\n\nThe bird pages are loaded from Wikipedia, and the map from OpenStreetMap.\n\nYou can delete your shared sightings in BirdNear. To delete your account or anonymous ID and everything you shared, use "Delete my account" in the settings. If you reported somebody’s post, the record of that report is kept, to stop abuse.\n\nThe app has no ads and sells no data. You can ask to see, correct or delete data about you. Signing in and sharing are for people aged 13 and over.',
  },
  he: {
    location_text: 'המיקום נשמר עם כל תצפית, ועוזר לפסול ציפורים שלא חיות באזור. הוא בשימוש רק כשהדף פתוח.',
    notifications_button: 'הפעלת התראות',
    notifications_text: 'קבלו התראה כשמדווחים על ציפור בסביבה, בזמן ש-BirdNear פתוח. אפשר לכבות בכל זמן.',
    always_listen_started: 'מקשיבים כל עוד BirdNear פתוח על המסך. אפשר לעצור כאן.',
    always_listen_hint: 'מקשיבה כל עוד BirdNear פתוח על המסך, ושומרת את הציפורים שנשמעו.',
    listening_stopped_battery: 'BirdNear ירד מהמסך.',
    delete_sighting_text: 'התצפית נמחקת מה-iPhone הזה עם הקול או התמונה. אם שיתפתם אותה מהחשבון הזה, היא נמחקת אצל כולם.',
    sign_in_failed: 'ההתחברות לא הצליחה. נסו שוב, ב-Safari.',
    camera_needed: 'אפשר גם לבחור תמונה מהגלריה.',
    alerts_open_only: 'ב-iPhone התראות מגיעות בזמן ש-BirdNear פתוח.',
    getting_ready: 'מתכוננים… בפעם הראשונה יורדים כ-45 MB.',
    find_download: 'אפשר לראות אילו ציפורים חיות עכשיו בסביבה. זה מוריד כ-15 MB, פעם אחת.',
    find_download_button: 'הצגת הציפורים',
    find_downloading: 'מוריד…',
    find_failed: 'אי אפשר להציג את הציפורים של האזור. כדאי לבדוק את החיבור לאינטרנט.',
    how_it_works_text: 'שומרים ציפורים ששומעים או רואים. כל אחת מוסיפה נקודות:\n\n• מין חדש: %1$d\n• מין שכבר יש באוסף, פעם ביום: %2$d\n• מקום חדש, ברוחב של כקילומטר: %3$d\n• כל משימה יומית: %4$d\n\nשומרים רק ציפורים שבאמת ראיתם או שמעתם בעצמכם.\n\nהציפור שלך גדלה עם הרמה, מביצה ועד ציפור שיר.\n\nציפורים נדירות לא מוסיפות יותר נקודות, והתקרבות לציפור לא מוסיפה כלום.\n\nהמשחק מחושב ב-iPhone, לפי הציפורים ששמרת. אף אחד אחר לא רואה את הנקודות שלך.',
    install: 'כדי לשמור את BirdNear כמו אפליקציה: ב-Safari לחצו על שיתוף ואז "הוסף למסך הבית".',
    about_text: 'BirdNear חינמית וללא פרסומות.\n\nקולות ציפורים מזוהים במודלים BirdNET 2.4 של K. Lisa Yang Center for Conservation Bioacoustics (Cornell Lab of Ornithology) ואוניברסיטת חמניץ, ברישיון CC BY-NC-SA 4.0 (creativecommons.org/licenses/by-nc-sa/4.0).\n\nBirdNear היא אפליקציה עצמאית. צוות BirdNET, ה-Cornell Lab of Ornithology ואוניברסיטת Chemnitz לא יצרו אותה ולא ממליצים עליה.\n\nתמונות מזוהות במודל של Google שאומן על תמונות iNaturalist, ברישיון Apache 2.0.\n\nהמידע על המזון ועל הנדידה מגיע מ-AVONET ‏(Tobias ואחרים, Ecology Letters 2022, ‏doi.org/10.1111/ele.13898), בקיצור, ברישיון CC BY 4.0 ‏(creativecommons.org/licenses/by/4.0). המסלולים הרגילים מחושבים בעזרת מודל המיקום של BirdNET.\n\nהטקסטים על הציפורים מוויקיפדיה (CC BY-SA 4.0). לכל תמונה וקול מוצגים היוצר והרישיון.\n\nהמפה מ-OpenStreetMap, מוצגת בעזרת Leaflet.',
    privacy_text: 'מה BirdNear עושה עם המידע שלכם\n\nאת BirdNear פיתח מפתח עצמאי. ליצירת קשר אפשר לכתוב לכתובת הדואר שמופיעה בדף שממנו הגעתם לאפליקציה.\n\nקולות ותמונות מזוהים ב-iPhone. שום דבר לא נשלח בלי שבחרתם.\n\nתצפיות שמורות, עם הקול, התמונה והמקום, נשארות ב-iPhone, בדפדפן. מחיקת נתוני האתר מוחקת אותן. הנקודות, הרמה והמשימות במשחק מחושבות ב-iPhone ולא נשלחות לשום מקום.\n\nאחרי הסכמה לשיתוף, כל תצפית חדשה ששומרים מתפרסמת לבד לכל המשתמשים: הציפור, השעה ומקום מעוגל לכקילומטר (10 ק"מ לציפורים נדירות). אם התחברתם עם Google, גם השם הפרטי מתפרסם. אפשר לכבות את השיתוף בהגדרות. הקול והתמונה אינם משותפים כרגע.\n\nההתראות מחושבות ב-iPhone, בזמן ש-BirdNear פתוח. המקום שלכם לא נשלח בשבילן.\n\nכדי להציג מה אחרים שיתפו, BirdNear נותנת ל-iPhone מזהה אנונימי ב-Google Firebase. מי שנכנס עם Google, השם וכתובת הדואר שלו נשמרים גם הם ב-Firebase. המידע המשותף נשמר באירופה. כל המידע נשלח מוצפן. משתמשים אחרים אף פעם לא רואים את כתובת הדואר שלכם.\n\nדפי הציפורים נטענים מוויקיפדיה, והמפה מ-OpenStreetMap.\n\nאפשר למחוק תצפיות ששיתפתם. למחיקת החשבון או המזהה האנונימי וכל מה ששיתפתם, בחרו "מחיקת החשבון" בהגדרות. אם דיווחתם על פוסט של מישהו, רישום הדיווח נשמר כדי למנוע ניצול לרעה.\n\nאין פרסומות והמידע לא נמכר. אפשר לבקש לראות, לתקן או למחוק מידע עליכם. ההתחברות והשיתוף מיועדים לבני 13 ומעלה.',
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
