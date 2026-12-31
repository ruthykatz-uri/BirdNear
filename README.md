# BirdNear

A free Android app, written in Java, that names birds by their sound or a photo, keeps a list of what
you found, and shares each saved bird with everyone who uses it, after you agreed to that once.

## What works

| Part | Needs |
| --- | --- |
| Name a bird by its sound (BirdNET, on the phone) | Nothing |
| Name a bird from a photo (on the phone) | Nothing |
| My sightings | Nothing |
| The game: points, levels, goals of the day, badges and a collection | Nothing |
| Explore, the game's map of birds that others found nearby | A Google Maps key and a Firebase project |
| Always-on listening, with a Stop button | Nothing |
| Bird of prey or not, food, and the usual yearly route of a bird | Nothing (its map: internet and a Google Maps key) |
| Bird pages from Wikipedia | Internet |
| Map: where you are, and where the birds of "My alerts" were last seen | A Google Maps key |
| Alerts tab: the birds that other users shared, live | A Firebase project |
| Accounts, sharing, Near me and World lists, reports | A Firebase project |
| Push alerts, eBird sightings, "Ask online" | Firebase paid plan and keys |
| iPhone web app that works like the Android app ([docs/IPHONE.md](docs/IPHONE.md)) | A Firebase project |

Without the keys the app still runs. The parts that need them say "coming soon".

The steps to add the keys are in [docs/LAUNCH.md](docs/LAUNCH.md), and what is left before Google Play is in
[docs/BEFORE-PUBLISHING.md](docs/BEFORE-PUBLISHING.md).

## Run it

1. Open this folder in [Android Studio](https://developer.android.com/studio) (version Panda 4 or newer).
2. Wait until it finishes downloading (several minutes the first time).
3. On the phone turn on **Developer options > USB debugging**, connect it and press **Run**.

In the Android Studio emulator, turn on the computer's microphone in **Extended Controls > Microphone**,
and set a location near you.

## Where things are

The code is in `app/src/main/java/com/yourname/birdnear`:

| Folder | Job |
| --- | --- |
| `ui` | The screens |
| `ml` | Recording, and the models that turn sound and photos into guesses |
| `data` | The one place screens ask for data |
| `data/local` | The database on the phone |
| `data/remote` | Firebase and Wikipedia |
| `background` | Work that runs when the app is closed |
| `data/game`, `data/badges` | The rules of the game |

The server is in `server`: the security rules and the cloud functions.

## How a sound becomes a sighting

1. `DetectFragment`: the Listen button.
2. `DetectViewModel`: runs the listening on background threads.
3. `AudioRecorder`: cuts the microphone's sound into pieces of 3 seconds.
4. `AudioClassifier`: BirdNET gives every bird a score.
5. `LocationFilter`: lowers birds that don't live near you in this season.
6. `GuessCollector`: keeps each bird's best score and picks the top three.
7. `ResultFragment`: shows them, and saves the one you choose.

## Tests

```bash
./gradlew testDebugUnitTest
```

The models are tested on a phone or an emulator:

```bash
./gradlew connectedDebugAndroidTest
```

The server is tested with the Firebase emulators (needs Node 20+ and Java 21):

```bash
cd server && npm install && (cd functions && npm install) && npm test
```

## Licences

- **BirdNET 2.4 sound models** by the Cornell Lab of Ornithology and Chemnitz University of Technology,
  [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/): the app must stay free, without
  ads, and credit BirdNET.
- **Photo model** by Google (Coral), trained on iNaturalist pictures, Apache 2.0.
- **What birds eat, and whether they travel**: AVONET (Tobias and others, 2022,
  [Ecology Letters](https://doi.org/10.1111/ele.13898)), shortened,
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The usual routes are made with BirdNET's
  location model, under its licence. `tools/make-bird-facts.py` makes and explains both lists.
- **Bird texts, pictures and sounds** come from Wikipedia and Wikimedia Commons, each with its licence.

The code was written with the help of an AI assistant (Claude).
