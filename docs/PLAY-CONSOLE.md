# Answers for the Play Console forms

Read each one against what the app does before you press Send. You are the one who declares it.

## Store settings

- App name: BirdNear. Free. No ads. Category: Education.
- Texts, icon, banner and screenshots: [store-listing.md](store-listing.md) and the `store` folder.
- Contact e-mail: Google shows it to everyone. Use an address you are happy to publish. The privacy,
  terms and deletion pages point people to it.
- Privacy policy: `https://birdnear.firebaseapp.com/privacy.html`
- Account deletion page: `https://birdnear.firebaseapp.com/delete-account.html`

## App access

All features work without signing in, except reporting a post, which uses any Google account.
No test password is needed.

## Foreground service (microphone)

- Type: microphone.
- What it is for: "Always listen". The user turns it on with a switch. The app keeps identifying bird
  sounds with the screen off and shows a notification with a Stop button. Sound stays on the phone.
- Google asks for a short video. Record the phone's screen: open BirdNear, turn on "Always listen",
  pull down the notifications to show it, turn the screen off and on, press Stop. Upload it to
  YouTube as "Unlisted" and paste the link.

## Data safety

Data is encrypted in transit: **yes**. Users can ask for deletion: **yes**, with the deletion page.
Nothing is sold, and there is no advertising. Firebase and Maps work for the app as service
providers.

| Data type | Collected | Optional | Why |
|---|---|---|---|
| Approximate location | yes | yes (sharing, which asks for “I agree” first, or alerts) | app functionality |
| Name | yes | yes (Google sign-in) | app functionality, account management |
| E-mail address | yes | yes (Google sign-in) | account management |
| User IDs | yes | no | app functionality, account management |
| Device or other IDs | yes | no | app functionality, analytics |
| Crash logs and diagnostics | yes (Google Maps) | no | analytics |
| App interactions | yes (map movements, Google Maps) | no | analytics |
| Other user-generated content (shared birds, reports) | yes | yes | app functionality |
| Precise location, audio, photos | no | | they stay on the phone |

"Shared" in Google's sense: saved birds are posted by themselves, but only after a screen in the app says
what is posted and the user taps "I agree". Google does not count a transfer as sharing when the user
agreed to it after such a clear notice. Read that screen, and Google's definition, before you declare it.
Check Google's current lists for the two libraries:
[Firebase](https://firebase.google.com/docs/android/play-data-disclosure),
[Maps](https://developers.google.com/maps/documentation/android-sdk/play-data-disclosure).

## Content rating

Category: utility or reference. Users can interact and share content: **yes**. Shares the user's
location with other users: **yes** (rounded, after the user agreed to sharing). Violence, sex, gambling, drugs: no.

## Target audience

13 and over. Not designed for children.

## Other declarations

Ads: no. News app: no. Health or finance features: no. Government app: no.

## Looking after shared posts

Google expects somebody to act on reports. Three reports hide a post by itself. Once a week, open the
[database](https://console.firebase.google.com/project/birdnear/database/birdnear-default-rtdb/data),
look at `reports`, and delete any post under `sightings` that breaks the rules. To stop a user who
keeps breaking them, disable the account under Authentication. Somebody who
never signed in can come back with a new anonymous account, so look more often if there is trouble.
