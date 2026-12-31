# Before publishing on Google Play

The app, the store file, the texts, the pictures and the form answers are ready. What is left needs you,
because Google wants the owner to do it.

The database rules went live on 30 December 2026 with version 1.7. Versions 1.8
and 1.9 use the same ones.

What is left, in this order:

1. **Open a Google Play developer account** at https://play.google.com/console/signup. It costs money
   once, and Google checks who you are, which can take some days. The owner must be 18 or older. If you
   are younger, a parent has to open it.
2. **Create the app** and fill in the forms. Every answer is in [PLAY-CONSOLE.md](PLAY-CONSOLE.md), and
   the texts and pictures are in [store-listing.md](store-listing.md).
3. **Upload** `release-1.9/BirdNear-1.9-google-play.aab` to **Closed testing**, and keep "Play
   App Signing" on.
4. **Register Google's signature**, or Google sign-in and the map fail in the store version. In Play
   Console, under *App integrity*, copy the SHA-1 and SHA-256 of the **app signing key**:
   - Firebase console, Project settings, the Android app, *Add fingerprint*: both, and those of your
     upload key (`tools/make-release.ps1` prints them).
   - Google Cloud, the project that holds the Maps key: allow `com.ruthykatz.birdnear` with the same
     SHA-1 values.
5. **Install it from the test link on a real phone** and try recording, playback, camera, Google
   sign-in, the map, sharing, reporting and account deletion.
6. **Get 12 testers for 14 days in a row**, if your account is a personal one opened after 13 November
   2023 ([Google's page](https://support.google.com/googleplay/android-developer/answer/14151465)).
   Everything for them is in [TESTERS.md](TESTERS.md). Then apply for production.

## The signing key

The store file is signed with the key in `BirdNear-keys` in your user folder. Keep that file and its
password somewhere safe, with a copy, and never send them to anybody. To build the store file again:

```powershell
powershell -ExecutionPolicy Bypass -File C:\Users\amirh\BirdNear\tools\make-release.ps1
```

The new file is then `app/build/outputs/bundle/release/app-release.aab`.

To make a new key with a new password, before the first upload only:

```powershell
powershell -ExecutionPolicy Bypass -File C:\Users\amirh\BirdNear\tools\make-release.ps1 -NewKey
```

## Good to know

- People who installed BirdNear from GitHub must uninstall it before installing from Google Play, and
  lose the birds saved on their phone.
- BirdNET's licence is for non-commercial use. BirdNear must stay free, without ads or payments. Whether
  a free app counts is not written on their pages, so ask them for a yes in writing. A message you can send to
  `ccb-birdnet@cornell.edu`:

  > Hello, I made BirdNear, a free Android app without ads or payments that names birds by their sound.
  > It uses the BirdNET 2.4 models on the phone, credits you and links to the CC BY-NC-SA 4.0 licence,
  > and says that it is independent and not endorsed by you. May I publish it on Google Play like this,
  > and is the name BirdNear fine with you? Thank you!

- The old Firestore database still serves version 1.2. When nobody uses 1.2 any more, delete its data
  and close its rules.
- If you turn on Firebase Storage or the cloud functions, sound and photos will leave the phone: update
  the privacy texts and the Data safety form first.
