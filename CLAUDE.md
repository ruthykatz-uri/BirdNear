# BirdNear

## The iPhone version follows the Android app

Whenever you change the Android app (`app/`), make the same change to the iPhone web app
(`server/web/`) in the same task. The user asked for this.

1. Make the Android change.
2. In `server`, run `npm run sync-web`. It copies the texts, colours, bird lists, models and the key
   numbers from the Android code into `server/web`.
3. Behaviour and screens are not copied by that: change them by hand. The files in `server/web` name
   the Java classes they follow (`detect.js`, `map.js`, `sightings.js`, `core.js` and so on).
   `server/web/texts.js` holds the few texts that differ on iPhone.
4. Run `npm test` in `server`. It fails when the copies are out of date. It cannot tell that a change
   in behaviour was left out, so check that yourself.

Do not publish (`firebase deploy`) unless the user asks.
