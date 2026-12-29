// The only file that talks to Firebase: Account.java, SharedSightings.java and OnlineFunctions.java of
// the app. Its settings come from Firebase Hosting (/__/firebase/init.json), so no keys are copied.
import shared from './generated/shared.js';

const SDK = 'https://www.gstatic.com/firebasejs/12.4.0';

let app;
let auth;
let db;
let a;
let f;
let st;
let fn;
let storage;

export let ready = false;

/** @returns false when there is no Firebase project behind this page. */
export async function start(onUser) {
  const answer = await fetch('/__/firebase/init.json');
  if (!answer.ok) {
    return false;
  }
  const config = await answer.json();
  const [appSdk, authSdk, firestore, storageSdk, functionsSdk] = await Promise.all(
    ['app', 'auth', 'firestore', 'storage', 'functions']
      .map((name) => import(`${SDK}/firebase-${name}.js`)));
  a = authSdk;
  f = firestore;
  st = storageSdk;
  fn = functionsSdk;
  app = appSdk.initializeApp(config);
  auth = a.getAuth(app);
  db = f.getFirestore(app);
  storage = config.storageBucket ? st.getStorage(app) : null;
  if (storage) {
    storage.maxUploadRetryTime = 8000; // Do not hold up the bird for its files.
  }
  // On the developer's computer ("npm run emulators") use the local copies, never the real data.
  if (location.hostname === 'localhost') {
    a.connectAuthEmulator(auth, 'http://localhost:9099', { disableWarnings: true });
    f.connectFirestoreEmulator(db, 'localhost', 8080);
    if (storage) {
      st.connectStorageEmulator(storage, 'localhost', 9199);
    }
    fn.connectFunctionsEmulator(fn.getFunctions(app), 'localhost', 5001);
  }
  ready = true;
  a.onAuthStateChanged(auth, (user) => {
    if (user) {
      onUser(currentUser());
    } else {
      // Reading needs a user too. Everybody starts anonymous, as in the Android app.
      a.signInAnonymously(auth).catch((error) => console.warn(error));
    }
  });
  return true;
}

export function currentUser() {
  const user = auth?.currentUser;
  if (!user) {
    return null;
  }
  // An account that began as an anonymous one has only the name that Google gave.
  const name = user.displayName || user.providerData.map((p) => p.displayName).find(Boolean) || null;
  return { uid: user.uid, name, email: user.email, anonymous: user.isAnonymous };
}

// Safari allows the sign-in window only straight from a tap: do not add an "await" before these.
export function signIn() {
  const google = new a.GoogleAuthProvider();
  const current = auth.currentUser;
  // "Linking" keeps the anonymous user's id. A Google account with an id of its own signs in to that.
  return (current?.isAnonymous ? a.linkWithPopup(current, google).catch((error) => {
    const credential = a.GoogleAuthProvider.credentialFromError(error);
    if (!credential) {
      throw error;
    }
    return a.signInWithCredential(auth, credential);
  }) : a.signInWithPopup(auth, google)).then(() => auth.currentUser.getIdToken(true));
}

export function signOut() {
  return a.signOut(auth);
}

/** Deletes the account and everything it shared. */
export function deleteAccount(hasFunctions) {
  const user = auth.currentUser;
  if (hasFunctions) {
    return call('deleteAccount').then(signOut);
  }
  // Firebase wants a fresh sign-in first, so Google's window opens.
  return a.reauthenticateWithPopup(user, new a.GoogleAuthProvider()).then(async () => {
    const posts = await f.getDocsFromServer(
      f.query(f.collection(db, 'sightings'), f.where('userId', '==', user.uid)));
    await Promise.all(posts.docs.map((post) => f.deleteDoc(post.ref)));
    await f.deleteDoc(f.doc(db, 'users', user.uid));
    // Last, so that if something above fails the user can try again.
    await a.deleteUser(user);
  });
}

/** A Firebase project on the free plan may have no room for files. The bird is posted without them. */
async function upload(blob, path, type) {
  if (!blob || !storage) {
    return null;
  }
  try {
    await st.uploadBytes(st.ref(storage, path), blob, { contentType: type });
    return path;
  } catch (error) {
    console.warn('The server did not take a file, so it is left out', error);
    return null;
  }
}

export async function post(id, sighting, photo, sound) {
  const folder = `media/${sighting.userId}/${id}`;
  sighting.photoUrl = await upload(photo, `${folder}.jpg`, 'image/jpeg');
  sighting.audioUrl = await upload(sound, `${folder}.wav`, 'audio/wav');
  await f.setDoc(f.doc(db, 'sightings', id), sighting);
}

export function fileUrl(path) {
  return st.getDownloadURL(st.ref(storage, path));
}

export function watchNewest(onList, onError) {
  const newest = f.query(f.collection(db, 'sightings'), f.where('hidden', '==', false),
    f.orderBy('timestamp', 'desc'), f.limit(shared.newestShared));
  return f.onSnapshot(newest,
    (snapshot) => onList(snapshot.docs.map((d) => ({ ...d.data(), id: d.id }))), onError);
}

export async function remove(id) {
  const post = f.doc(db, 'sightings', id);
  const found = await f.getDoc(post).catch(() => null);
  for (const path of [found?.data()?.photoUrl, found?.data()?.audioUrl]) {
    if (path && storage) {
      st.deleteObject(st.ref(storage, path)).catch((error) => console.warn(error));
    }
  }
  await f.deleteDoc(post);
}

export function report(sightingId, userId, reason) {
  const post = f.doc(db, 'sightings', sightingId);
  // The report and the post's new count are saved together. Three reports hide the post.
  return f.runTransaction(db, async (transaction) => {
    const reportCount = ((await transaction.get(post)).data().reportCount || 0) + 1;
    transaction.set(f.doc(db, 'reports', `${sightingId}_${userId}`),
      { sightingId, userId, reason, createdAt: Date.now() });
    transaction.update(post, { reportCount, hidden: reportCount >= shared.reportsToHide });
  });
}

export async function call(name, data) {
  return (await fn.httpsCallable(fn.getFunctions(app), name)(data)).data;
}
