# From this project to Google Play

For BirdNear itself, steps 1 to 4 are done. What is left is in [BEFORE-PUBLISHING.md](BEFORE-PUBLISHING.md).
This page is for setting everything up from zero.

Do these in order. If you are under 18, a parent or coach has to open the accounts.

## 1. Choose the app's ID (before anything else)

It is `com.ruthykatz.birdnear`, in `app/build.gradle`. The Google Maps key and the Firebase project
are tied to it, and it can never change after the first upload.

## 2. Google Maps key

1. In [Google Cloud](https://console.cloud.google.com/) enable **Maps SDK for Android**.
2. Create an API key and limit it to your app's ID and signing fingerprint.
3. Add to `local.properties`: `MAPS_API_KEY=...`

## 3. Firebase

1. Create a project in the [Firebase console](https://console.firebase.google.com/) and add an Android app.
2. Turn on **Authentication** (Anonymous and Google), **Realtime Database**, **Storage** and **Cloud Messaging**.
3. Add to `local.properties` the values from the project's settings:

```
FIREBASE_PROJECT_ID=
FIREBASE_APP_ID=
FIREBASE_API_KEY=
FIREBASE_DATABASE_URL=
FIREBASE_STORAGE_BUCKET=
FIREBASE_SENDER_ID=
GOOGLE_WEB_CLIENT_ID=
# Only after the functions are deployed (paid plan). It shows "Ask online" and eBird's birds:
FIREBASE_FUNCTIONS=true
```

   `FIREBASE_DATABASE_URL` is the address at the top of the Realtime Database page. If the database is not
   in Belgium (`europe-west1`), change `DATABASE_REGION` in `server/functions/index.js` too.
4. Cloud functions and Storage need the pay-as-you-go plan. Set a budget alert first.
5. Publish the server, from the `server` folder:

```bash
npx firebase login
npx firebase use YOUR_PROJECT_ID
npx firebase functions:secrets:set EBIRD_API_KEY
npx firebase functions:secrets:set GEMINI_API_KEY
npx firebase deploy
```

The eBird key is free at <https://ebird.org/api/keygen>. The Gemini key is made in Google AI Studio.

## 4. Sign the release

```bash
keytool -genkeypair -v -keystore birdnear.jks -alias birdnear -keyalg RSA -keysize 2048 -validity 10000
```

Keep the file and passwords safe, and never put them in Git. Add to `local.properties`:

```
KEYSTORE_FILE=birdnear.jks
KEYSTORE_PASSWORD=
KEY_ALIAS=birdnear
KEY_PASSWORD=
```

Then build the file Google Play takes, `app/build/outputs/bundle/release/app-release.aab`:

```bash
./gradlew bundleRelease
```

## 5. Google Play

1. Open a [Play Console](https://play.google.com/console) developer account (one-time fee).
2. Create the app and fill in the store page from [store-listing.md](store-listing.md).
3. Publish [privacy.md](privacy.md) on a public web page, with a contact address, and give its link.
4. Give a web page where people can ask to delete their account.
5. A new personal account needs a **closed test with at least 12 testers for 14 days** before publishing.

## Check on a real phone before the test

The project was tested on an emulator only. Please check:

- A real bird, outdoors, by sound and by photo.
- Always-on listening for a few hours, and how much battery it uses.
- The map, sign-in with Google, sharing and a push alert, after adding the keys.
- "Ask online" and eBird, after adding their keys.
