// The only file that talks to Firebase. Its settings come from Firebase Hosting itself
// (/__/firebase/init.json), so there are no keys to copy here.
const SDK = 'https://www.gstatic.com/firebasejs/12.4.0';

let auth;
let db;
let a;
let f;

/** @returns false when there is no Firebase project behind this page. */
export async function start(onUser) {
  const answer = await fetch('/__/firebase/init.json');
  if (!answer.ok) {
    return false;
  }
  const config = await answer.json();
  const [app, authSdk, firestore] = await Promise.all([
    import(`${SDK}/firebase-app.js`),
    import(`${SDK}/firebase-auth.js`),
    import(`${SDK}/firebase-firestore.js`),
  ]);
  a = authSdk;
  f = firestore;
  const instance = app.initializeApp(config);
  auth = a.getAuth(instance);
  db = f.getFirestore(instance);
  // On the developer's computer ("npm run emulators") use the local copies, never the real data.
  if (location.hostname === 'localhost') {
    a.connectAuthEmulator(auth, 'http://localhost:9099', { disableWarnings: true });
    f.connectFirestoreEmulator(db, 'localhost', 8080);
  }
  a.onAuthStateChanged(auth, (user) => {
    if (user) {
      onUser({ uid: user.uid, name: user.displayName, anonymous: user.isAnonymous });
    } else {
      // Reading needs a user too. Everybody starts anonymous, as in the Android app.
      a.signInAnonymously(auth).catch((error) => console.warn(error));
    }
  });
  return true;
}

// Safari allows the sign-in window only straight from a tap: do not add an "await" before it.
export function signIn() {
  return a.signInWithPopup(auth, new a.GoogleAuthProvider());
}

export function signOut() {
  return a.signOut(auth);
}

export function newId() {
  return crypto.randomUUID();
}

export function post(id, sighting) {
  return f.setDoc(f.doc(db, 'sightings', id), sighting);
}

export function watchNewest(onList, onError) {
  const newest = f.query(f.collection(db, 'sightings'), f.where('hidden', '==', false),
    f.orderBy('timestamp', 'desc'), f.limit(300));
  return f.onSnapshot(newest,
    (snapshot) => onList(snapshot.docs.map((d) => ({ ...d.data(), id: d.id }))), onError);
}

export function remove(id) {
  return f.deleteDoc(f.doc(db, 'sightings', id));
}

export function report(sightingId, userId, reason) {
  return f.setDoc(f.doc(db, 'reports', `${sightingId}_${userId}`),
    { sightingId, userId, reason, createdAt: Date.now() });
}
