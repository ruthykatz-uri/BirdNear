// The only file that talks to Firebase: Account.java, SharedSightings.java and OnlineFunctions.java of
// the app. Its settings come from Firebase Hosting (/__/firebase/init.json), so no keys are copied.
import shared from './generated/shared.js';
import settings from './vendor/settings.js';

const SDK = 'https://www.gstatic.com/firebasejs/12.4.0';

let app;
let auth;
let db;
let a;
let r;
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
  const [appSdk, authSdk, database, storageSdk, functionsSdk] = await Promise.all(
    ['app', 'auth', 'database', 'storage', 'functions']
      .map((name) => import(`${SDK}/firebase-${name}.js`)));
  a = authSdk;
  r = database;
  st = storageSdk;
  fn = functionsSdk;
  const local = location.hostname === 'localhost';
  if (local) {
    config.databaseURL = `https://${config.projectId}-default-rtdb.firebaseio.com`;
  } else {
    config.databaseURL ||= settings.databaseUrl;
  }
  app = appSdk.initializeApp(config);
  auth = a.getAuth(app);
  db = r.getDatabase(app);
  storage = config.storageBucket ? st.getStorage(app) : null;
  if (storage) {
    storage.maxUploadRetryTime = 8000; // Do not hold up the bird for its files.
  }
  // On the developer's computer ("npm run emulators") use the local copies, never the real data.
  if (local) {
    a.connectAuthEmulator(auth, 'http://localhost:9099', { disableWarnings: true });
    r.connectDatabaseEmulator(db, 'localhost', 9000);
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

/** @returns the ids of the deleted posts */
async function deleteAllOf(uid) {
  const posts = await r.get(
    r.query(r.ref(db, 'sightings'), r.orderByChild('userId'), r.equalTo(uid)));
  const ids = Object.keys(posts.val() ?? {});
  await Promise.all(ids.map((id) => r.remove(sightingAt(id))));
  await r.remove(r.ref(db, `users/${uid}`));
  return ids;
}

/**
 * Safari allows the sign-in window only straight from a tap: do not add an "await" before these.
 *
 * "Linking" keeps the anonymous user's id. If this Google account has an id of its own, we sign in to
 * that one. Nobody could ever delete the posts of the anonymous user again, so they are taken back
 * first, and shared again by the new user.
 *
 * @param takenBack gets the ids of those posts
 */
export function signIn(takenBack) {
  const google = new a.GoogleAuthProvider();
  const current = auth.currentUser;
  return (current?.isAnonymous ? a.linkWithPopup(current, google).catch(async (error) => {
    const credential = error.code === 'auth/credential-already-in-use'
      && a.GoogleAuthProvider.credentialFromError(error);
    if (!credential) {
      throw error;
    }
    const ids = await deleteAllOf(current.uid);
    try {
      await a.signInWithCredential(auth, credential);
    } finally {
      takenBack(ids);
    }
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
  if (user.isAnonymous) {
    // Firebase may refuse to delete an old anonymous user. It is empty by now, and nobody can use it
    // any more.
    return deleteAllOf(user.uid).then(() => a.deleteUser(user)
      .catch(() => a.signOut(auth)));
  }
  // Firebase wants a fresh sign-in first, so Google's window opens.
  return a.reauthenticateWithPopup(user, new a.GoogleAuthProvider()).then(async () => {
    await deleteAllOf(user.uid);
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

const sightingAt = (id) => r.ref(db, `sightings/${id}`);

export async function post(id, sighting, photo, sound) {
  const folder = `media/${sighting.userId}/${id}`;
  sighting.photoUrl = await upload(photo, `${folder}.jpg`, 'image/jpeg');
  sighting.audioUrl = await upload(sound, `${folder}.wav`, 'audio/wav');
  try {
    await r.set(sightingAt(id), sighting);
  } catch (error) {
    // The rules refuse to post twice. If the connection broke before the server's answer arrived,
    // the post is there already.
    const found = await r.get(sightingAt(id)).catch(() => null);
    if (found?.val()?.userId !== sighting.userId) {
      throw error;
    }
  }
}

export function fileUrl(path) {
  return st.getDownloadURL(st.ref(storage, path));
}

export function watchNewest(onList, onError) {
  // Hidden posts have no "shownAt", so a list that starts at 1 leaves them out.
  const newest = r.query(r.ref(db, 'sightings'), r.orderByChild('shownAt'), r.startAt(1),
    r.limitToLast(shared.newestShared));
  return r.onValue(newest, (snapshot) => {
    const list = [];
    snapshot.forEach((child) => {
      list.push({ ...child.val(), id: child.key });
    });
    onList(list.reverse()); // The database gives the oldest first.
  }, onError);
}

export async function remove(id) {
  const found = await r.get(sightingAt(id)).catch(() => null);
  for (const path of [found?.val()?.photoUrl, found?.val()?.audioUrl]) {
    if (path && storage) {
      st.deleteObject(st.ref(storage, path)).catch((error) => console.warn(error));
    }
  }
  await r.remove(sightingAt(id));
}

/**
 * Anybody can get a new anonymous account at any time. So a report without a Google account is kept for
 * the developer to read, but does not count towards hiding the post.
 */
export async function report(sightingId, reason, tries = 4) {
  const { uid: userId, isAnonymous } = auth.currentUser;
  const count = ((await r.get(r.child(sightingAt(sightingId), 'reportCount'))).val() || 0) + 1;
  const post = `sightings/${sightingId}`;
  // All of these are saved together, or none of them. The rules check the count.
  const changes = {
    [`reports/${sightingId}_${userId}`]: { sightingId, userId, reason, createdAt: Date.now() },
  };
  if (!isAnonymous) {
    changes[`${post}/reportCount`] = count;
    if (count >= shared.reportsToHide) {
      changes[`${post}/hidden`] = true;
      changes[`${post}/shownAt`] = null;
    }
  }
  try {
    await r.update(r.ref(db), changes);
  } catch (error) {
    if (tries <= 1) {
      throw error;
    }
    // Somebody else may have reported it in between, so count again.
    await report(sightingId, reason, tries - 1);
  }
}

export async function call(name, data) {
  return (await fn.httpsCallable(fn.getFunctions(app), name)(data)).data;
}
