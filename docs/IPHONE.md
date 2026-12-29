# BirdNear for iPhone

iPhone users open a web page (in `server/web`), report the birds they see, and those reports reach the
Android app. There is nothing to install from the App Store, and no Apple developer account is needed.

| On the iPhone page | Only in the Android app |
| --- | --- |
| Report a bird, chosen by name, with your place | Naming a bird by sound or photo |
| See the last week's reports and how far they are | Map, life list, badges |
| English and Hebrew, "Add to Home Screen" | Alerts on the phone itself |

## Set it up (once)

The iPhone page and the Android app must use the same Firebase project. The free plan is enough.
If you are under 18, a parent or coach has to open the account.

1. In the [Firebase console](https://console.firebase.google.com/) create a project.
2. Add an **Android app** with the ID `com.ruthykatz.birdnear`, and add the SHA-1 fingerprint of your
   signing key (Google sign-in on Android needs it). Then add a **Web app**.
3. Turn on **Authentication** (Anonymous and Google) and **Firestore**.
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
npx firebase deploy --only "firestore,hosting" --project YOUR_PROJECT_ID
```

6. Send iPhone users to `https://YOUR_PROJECT_ID.firebaseapp.com`. Use this address, not the
   `.web.app` one: Google sign-in in Safari is set up for it.

## Try it

1. On Android: in Settings turn on alerts, allow notifications and location, and open the map once.
2. On the iPhone: sign in with a **different** Google account (you are not alerted about your own
   reports), choose a bird, tap "Use my location" and share.
3. On Android: close BirdNear and open it again. A notification appears, and the bird is in "My alerts".

## When do alerts arrive?

- **Free plan:** when the Android app is opened, and about every 3 hours in the background. Only reports
  from the last 24 hours and inside your alert distance count, at most three at a time.
- **Within seconds:** needs the pay-as-you-go plan and the cloud functions (`npx firebase deploy`, see
  [LAUNCH.md](LAUNCH.md)). Set a budget alert first.

On the free plan there is no Storage, so sharing a sighting **with a photo or sound** from Android does
not work. Reports from the iPhone page have neither.

`server/web/species.txt` is a copy of the app's list of birds. Copy it again if that list changes.
