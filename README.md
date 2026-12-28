# BirdNear

An Android app in Java that identifies birds by sound and by photo. It is built one step at a time,
following the "Build phases" section of the bird detector app plan.

**Done: step 1 of 8, the skeleton.** The four tabs, Hebrew and English, the welcome screens with the
permissions, and a database with made-up sightings. The app does not identify birds yet. That starts
in step 2, with the Listen button.

## Run it on your phone

1. Install [Android Studio](https://developer.android.com/studio), version Panda 4 (2025.3.4) or newer.
2. Choose **File > Open** and pick this folder. Wait until the progress bar at the bottom finishes. The
   first time takes several minutes, because the libraries are downloaded.
3. On the phone, open **Settings > About phone** and tap **Build number** seven times. Then turn on
   **USB debugging** in **Developer options**.
4. Connect the phone with a USB cable and press **Run** (the green triangle).

Two useful tricks while testing:

- To see the welcome screens again: **Settings > Apps > BirdNear > Storage > Clear storage**. This also
  deletes the app's database.
- To see the app in the other language (Android 13 and up): **Settings > Apps > BirdNear > Language**.

## Where things are

The Java code is in `app/src/main/java/com/yourname/birdnear`:

| Package | Job |
| --- | --- |
| `ui` | The screens |
| `data` | The one place screens ask for data |
| `data.local` | The database on the phone |

The packages `ml`, `data.remote` and `background` from the plan are added when their step comes.

What the screens look like is in `app/src/main/res`: `layout` for the screens, `values` for the English
text and colours, and `values-iw` for the Hebrew text. The folders ending in `-land` are used when the
phone is held sideways, and the ones ending in `-night` in dark mode.

## Reading the code for the first time

Follow one sighting on its way from the database to the screen:

1. `SightingEntity`: what a sighting is. A class with fields.
2. `SightingDao`: how to ask for sightings. An interface with SQL.
3. `AppDatabase`: the database file itself, opened once and shared.
4. `SightingRepository`: where the screens get their data.
5. `SightingsViewModel`: keeps the list while the phone is turned.
6. `SightingsFragment`: watches the list and shows it.
7. `SightingAdapter`: turns each sighting into a row.

Every class starts with a comment that explains its job. New Java words, such as "static" or "lambda",
are explained in the comments where they are used.

## Tests

`./gradlew test` checks the database, the tabs and the welcome screens on the computer, without a phone.
