# Before publishing on Google Play

Only the owner can do these. In this order:

1. **Put the web pages online** (they are needed for the forms):

   ```powershell
   cd C:\Users\amirh\BirdNear\server; npx firebase deploy --only hosting
   ```

2. **Make your signing key and the file for Google.** You choose the password and type it yourself:

   ```powershell
   powershell -ExecutionPolicy Bypass -File C:\Users\amirh\BirdNear\tools\make-release.ps1
   ```

   Keep the key file and the password somewhere safe, with a copy. Never send them to anybody.

3. **Open a Google Play developer account** (a one-time fee) and create the app.
4. **Upload** `app/build/outputs/bundle/release/app-release.aab` to **Closed testing** and keep
   "Play App Signing" on.
5. **Register Google's signature**, or Google sign-in and the map fail in the store version. In Play
   Console, under *App integrity*, copy the SHA-1 and SHA-256 of the **app signing key**, and those of
   your upload key (step 2 prints them):
   - Firebase console, Project settings, the Android app, *Add fingerprint*: all four.
   - Google Cloud, the project that holds the Maps key: restrict it to `com.ruthykatz.birdnear` with
     the two SHA-1 values, plus the debug one if you still test with your own builds.
6. **Fill in the forms**: [PLAY-CONSOLE.md](PLAY-CONSOLE.md).
7. **Test** on a real phone, from the store's test link: recording, playback, camera, Google sign-in,
   sharing, reporting, alerts, account deletion.
8. **Testers.** A personal account opened after 13 November 2023 needs at least 12 testers signed up
   for 14 days in a row
   ([Google's page](https://support.google.com/googleplay/android-developer/answer/14151465)). Then
   apply for production access.

People who installed BirdNear from GitHub must uninstall it before installing from Google Play, and
lose the birds saved on their phone.

Later:

- The old Firestore database still serves version 1.2. When nobody uses 1.2 any more, delete its data
  and close its rules.
- If you turn on Firebase Storage or the cloud functions, sound and photos will leave the phone:
  update the privacy texts first.
