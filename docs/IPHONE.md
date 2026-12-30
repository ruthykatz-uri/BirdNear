# BirdNear for iPhone

iPhone users open a web page (in `server/web`) that works like the Android app: naming a bird by sound
or photo, the map, sightings, life list, bird pages, settings and alerts. There is nothing to install
from the App Store, and no Apple developer account is needed.

| Different on iPhone | Why |
| --- | --- |
| "Always listen" works only while BirdNear is on the screen | A web page may not record in the background |
| Alerts arrive only while BirdNear is open | A closed page gets no notifications here |
| The first identification downloads about 45 MB, then works without internet | The models are not installed with an app |
| "Take a photo" opens the iPhone's camera | |
| The map is from OpenStreetMap, and "Directions" opens Apple Maps | Needs no key |

## Keep it like the Android app

After changing the Android app, run this in the `server` folder:

```powershell
npm run sync-web
```

It copies the texts, colours, bird lists, models and key numbers from the Android code. Changes to
behaviour or screens are made by hand in `server/web` (see [CLAUDE.md](../CLAUDE.md)). `npm test` fails
when the copies are out of date, and publishing runs the copy step by itself.

## Set it up (once)

The iPhone page and the Android app must use the same Firebase project. The free plan is enough.
If you are under 18, a parent or coach has to open the account.

1. In the [Firebase console](https://console.firebase.google.com/) create a project.
2. Add an **Android app** with the ID `com.ruthykatz.birdnear`, and add the SHA-1 fingerprint of your
   signing key (Google sign-in on Android needs it). Then add a **Web app**.
3. Turn on **Authentication** (Anonymous and Google) and **Realtime Database**.
4. Put the Android values in `local.properties` (the names are in [LAUNCH.md](LAUNCH.md), step 3), and
   install the app on your phone again.
5. Install [Node.js](https://nodejs.org/), then run these in the `server` folder:

```powershell
npm install
```

```powershell
npx firebase login
```

```powershell
npx firebase deploy --only "database,hosting" --project YOUR_PROJECT_ID
```

6. Send iPhone users to `https://YOUR_PROJECT_ID.firebaseapp.com`. Use this address, not the
   `.web.app` one: Google sign-in in Safari is set up for it.

## Try it

1. On Android: in Settings turn on alerts, allow notifications and location, and open the map once.
2. On the iPhone: tap "I agree" on the welcome page about sharing. Signing in is not needed. If you do sign
   in, use a **different** Google account (you are not alerted about your own reports). Identify a bird and
   save it, with location allowed.
3. On Android: close BirdNear and open it again. A notification appears, and the bird is in "My alerts".
   The bird is also in the Alerts tab, which shows what other users shared even when notifications are off.

## Wrong or rude posts

A post that three different signed-in users report is hidden from everyone but its owner. The database rules
check the count, so this works on the free plan too.

## Where are the birds?

In the Firebase console open **Realtime Database**. Every shared bird is under `sightings`, and the list
changes by itself. The free plan allows 100 phones connected at the same moment.

## When do alerts arrive?

- **Free plan:** within seconds while the Android app is open, and about every 15 minutes in the
  background (Android may wait longer to save battery). Only reports from the last 24 hours and inside
  your alert distance count, at most three at a time.
- **Within seconds, also when the app is closed:** needs the pay-as-you-go plan and the cloud functions (`npx firebase deploy`, see
  [LAUNCH.md](LAUNCH.md)). Set a budget alert first.

On the free plan there is no Storage, so a shared sighting arrives **without its photo or sound**.

The bird models are about 45 MB for each new iPhone, and Firebase's free hosting allows about 360 MB of
downloads a day.
