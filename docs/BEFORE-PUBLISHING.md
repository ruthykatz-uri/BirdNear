# Before publishing on Google Play

Only the owner can do these.

1. Put your e-mail address in place of "[add your e-mail address here before publishing]" in
   `docs/privacy.md`, `docs/terms.md`, `docs/delete-account.md` and the three pages in `server/web`.
2. Publish the web pages (`firebase deploy --only hosting` in `server`).
3. Make your own signing key and build a release bundle (see "release" in `app/build.gradle`). The APK
   for testing is signed with Android's debug key, which Google Play refuses.
4. In Google Cloud, restrict the two API keys to the package `com.ruthykatz.birdnear` and your SHA-1.
5. Fill in Play Console: data safety, content rating, target audience, privacy and deletion links
   (see `docs/store-listing.md`).
6. If you turn on Firebase Storage or the cloud functions later, sound and photos will leave the phone:
   update the privacy texts first.
