# Answers for the Play Console forms

Copy these into the forms. Read each one against what the app does before you press Send: you are the
one who declares it. Checked against Google's pages on 30 December 2026.

## Create app

- App name: `BirdNear`. Default language: English (United States). App, not game. Free.
  The points and levels are a small part of a tool that names birds.
- Then add a translation: Hebrew.

## Store settings

- Category: Education. No ads.
- Texts and pictures: [store-listing.md](store-listing.md) and the `store` folder.
- Contact e-mail: Google shows it to everyone. Use an address you are happy to publish. The privacy,
  terms and deletion pages point people to it.
- Privacy policy: `https://birdnear.firebaseapp.com/privacy.html`

## App access

Choose "All functionality is available without special access". If Google asks for instructions:

> No account is needed for any feature. On the first screens tap "I agree" to try sharing. To see
> reporting and blocking: open the Alerts tab, choose World and tap any bird. "Report post or person"
> and "Block this person" are on the panel that opens. Birds appear there when other users share them.

## Permissions: precise location

Google requires this form from 27 January 2027 for every app with `ACCESS_FINE_LOCATION`.

- What the app does with it:

> BirdNear is a field diary with a map. When the user saves a bird, the exact spot is stored on the
> phone and shown on the user's own map, with walking directions back to it. The map also shows a blue
> dot where the user stands. Location is read only while the app is open, after the user allowed it.

- Why approximate location is not enough:

> Approximate location can be about two kilometres off. A pin that far away cannot lead anybody back to
> a tree, a pond or a bush, and the blue dot would be on the wrong path. Users can still choose
> "Approximate" in Android's question, and everything else keeps working.

- Leaves the phone? Never exactly. Shared birds and the place for alerts are rounded to about 1 km, and
  to about 10 km for rare birds.
- If Google still says no: delete the line with `ACCESS_FINE_LOCATION` in `AndroidManifest.xml` and
  build again. The app then works with the approximate place.

## Foreground service: microphone

- Use case: background audio access.
- What it does:

> "Always listen": the user turns on a switch, and BirdNear keeps naming the birds it hears while the
> screen is off, for example during a walk or in the garden. A notification with a Stop button is shown
> the whole time. The sound is analysed on the phone and is not sent anywhere.

- What happens if Android delays or stops it:

> Bird song cannot be repeated. If the service starts late or is stopped, the birds that sing in that
> time are missed, which is the only thing the user turned it on for.

- Video link: upload `docs/store/always-listen-demo.mp4` to YouTube as "Unlisted" and paste the link.

## Data safety

- Does the app collect or share data? **Yes**. Encrypted in transit? **Yes**.
- Account creation: **OAuth** (Google). The app also works without an account.
- Delete account link: `https://birdnear.firebaseapp.com/delete-account.html`
- Can users ask for some data to be deleted without deleting the account? **Yes**, same link: single
  posts can be deleted in the app.
- Shared with other companies? **No** for every row. Firebase and Google Maps work for the app as
  service providers, and other users see a bird only after the user agreed on a clear screen.

| Data type | Collected | Optional | Why |
|---|---|---|---|
| Approximate location | yes | yes (sharing or alerts) | app functionality |
| Name | yes | yes (Google sign-in) | app functionality, account management |
| E-mail address | yes | yes (Google sign-in) | account management |
| User IDs | yes | no | app functionality, account management |
| Device or other IDs | yes | no | app functionality, analytics |
| Crash logs and diagnostics | yes (Google Maps) | no | analytics |
| App interactions | yes (map movements, Google Maps) | no | analytics |
| Other user-generated content (shared birds, reports) | yes | yes | app functionality |
| Precise location, audio, photos | no | | they stay on the phone |

Google's own lists for the two libraries:
[Firebase](https://firebase.google.com/docs/android/play-data-disclosure),
[Maps](https://developers.google.com/maps/documentation/android-sdk/play-data-disclosure).

## Content rating

Category: utility, productivity, communication or other. Users can interact: **yes**. Users can share
content: **yes**, only the name of a bird from the app's own list, with time and rounded place. Shares
the user's location with other users: **yes** (rounded, after they agreed). Reporting and blocking:
**yes**. Violence, sex, gambling, drugs, bad language: no.

## Target audience

13 and over. Not designed for children.

Google looks at the pictures and words itself, and may find that a drawn bird or a game attracts children.
That is why the drawn bird is not in the icon, the feature graphic or the first picture, and why the app
says "Under 13: only together with a parent". If Google still asks for the Families rules, do not just
change the answer: the shared posts, the map and Google sign-in would need changes first.

## Other declarations

Advertising ID: the app does not use it. Ads: no. News: no. Health: no. Financial features: no.
Government app: no.

## Looking after shared posts

Google expects somebody to read the reports and act in good time.

- Three reports from people with a Google account hide a post by itself.
- Anybody can report without an account. Those reports are kept but do not hide anything, because one
  person can make many anonymous accounts.

Once a week, and daily in the first weeks, open the
[database](https://console.firebase.google.com/project/birdnear/database/birdnear-default-rtdb/data) and
look at `reports`:

- `reason` is `wrong`, `abusive`, `sensitive` (such as a nest) or `user` (the person, not the post).
- `sightingId` is the post under `sightings`. Delete it there if it breaks the rules.
- For a person, take the post's `userId` and disable that account under Authentication. Somebody who
  never signed in can come back with a new anonymous account, so look more often if there is trouble.
