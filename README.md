# BirdNear

An Android app in Java that identifies birds by sound and by photo. It is built one step at a time,
following the "Build phases" section of the bird detector app plan.

**Done: step 2 of 8, Listen.** Tap the button on the Detect tab, and BirdNET names the bird on the phone
itself, without internet. The Result screen shows up to three guesses, and a saved one appears in the
Sightings tab with its sound. Photos, the map and the bird pages come in step 3.

## Run it on your phone

1. Install [Android Studio](https://developer.android.com/studio), version Panda 4 (2025.3.4) or newer.
2. Choose **File > Open** and pick this folder. Wait until the progress bar at the bottom finishes. The
   first time takes several minutes, because the libraries are downloaded.
3. On the phone, open **Settings > About phone** and tap **Build number** seven times. Then turn on
   **USB debugging** in **Developer options**.
4. Connect the phone with a USB cable and press **Run** (the green triangle).

The Android Studio emulator works too. Before you test the Listen button there, open **Extended
Controls** (the three dots next to the phone):

- **Microphone**: turn on the option to use the computer's microphone. It is off by default.
- **Location**: choose a point in your area. The emulator starts in California, and the app rules out
  birds that don't live near the phone.

Two useful tricks while testing:

- To see the welcome screens again: **Settings > Apps > BirdNear > Storage > Clear storage**. This also
  deletes the app's database.
- To see the app in the other language (Android 13 and up): **Settings > Apps > BirdNear > Language**.

## Where things are

The Java code is in `app/src/main/java/com/yourname/birdnear`:

| Package | Job |
| --- | --- |
| `ui` | The screens |
| `ml` | Recording, and the BirdNET models that turn sound into guesses |
| `data` | The one place screens ask for data |
| `data.local` | The database on the phone |

The packages `data.remote` and `background` from the plan are added when their step comes.
The models and the list of birds are in `app/src/main/assets/birdnet`.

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

### How a sound becomes a sighting

1. `DetectFragment`: the Listen button.
2. `DetectViewModel`: runs the listening on two background threads.
3. `AudioRecorder`: turns the microphone into windows of 3 seconds.
4. `AudioClassifier`: BirdNET gives every species a score.
5. `LocationFilter`: rules out birds that don't live at your place in this season.
6. `GuessCollector`: keeps the best score of each bird and picks the top three.
7. `ResultFragment`: shows them, and saves the chosen one through `SightingRepository`.

## Tests

`./gradlew test` checks everything except the microphone and the models on the computer, without a phone.

## Licences

The BirdNET 2.4 models are by the K. Lisa Yang Center for Conservation Bioacoustics at the Cornell Lab of
Ornithology and Chemnitz University of Technology. Their licence is
[CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/): the app must stay free, without
ads, and must credit BirdNET. The names of the birds come from the BirdNET label files.
