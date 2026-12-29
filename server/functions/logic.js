// The parts of the server that only calculate, so they can be tested without any cloud.
const { distanceBetween } = require('geofire-common');

/** Posts with this many reports are hidden. */
const REPORTS_TO_HIDE = 3;

/** Which users should hear about a new sighting. */
function usersToAlert(sighting, users) {
  if (sighting.hidden || sighting.lat == null) {
    return [];
  }
  return users.filter((user) => {
    if (user.uid === sighting.userId || !user.alertsOn
        || typeof user.fcmToken !== 'string' || !user.fcmToken
        || typeof user.lat !== 'number' || typeof user.lng !== 'number') {
      return false;
    }
    // An empty list of species means "tell me about every bird".
    if (user.alertSpecies?.length && !user.alertSpecies.includes(sighting.speciesCode)) {
      return false;
    }
    const km = distanceBetween([user.lat, user.lng], [sighting.lat, sighting.lng]);
    return km <= (user.alertRadiusKm || 10);
  });
}

/** Turns eBird's answer into the few fields the app uses. */
function fromEbird(observations) {
  return observations
    .filter((o) => o.speciesCode && typeof o.lat === 'number' && !o.locationPrivate)
    .map((o) => ({
      speciesCode: o.speciesCode,
      scientificName: o.sciName || '',
      nameEn: o.comName || '',
      observedAt: o.obsDt || '',
      place: o.locName || '',
      lat: o.lat,
      lng: o.lng,
    }));
}

/** The question for the online AI. */
function identifyPrompt(kind) {
  const what = kind === 'audio' ? 'sound recording' : 'photo';
  return `Which bird species is in this ${what}? Answer only with JSON: `
    + '{"guesses":[{"scientificName":"...","confidence":0.0}]} with at most 3 guesses, the most '
    + 'likely first, confidence from 0 to 1. If there is no bird, answer {"guesses":[]}.';
}

/** Reads the answer of the online AI, which may not be what was asked for. */
function readGuesses(text) {
  const match = /\{[\s\S]*\}/.exec(text || '');
  if (!match) {
    return [];
  }
  let answer;
  try {
    answer = JSON.parse(match[0]);
  } catch {
    return [];
  }
  return (Array.isArray(answer.guesses) ? answer.guesses : [])
    .filter((g) => typeof g?.scientificName === 'string' && typeof g.confidence === 'number')
    .slice(0, 3)
    .map((g) => ({
      scientificName: g.scientificName.slice(0, 100),
      confidence: Math.max(0, Math.min(1, g.confidence)),
    }));
}

module.exports = { REPORTS_TO_HIDE, usersToAlert, fromEbird, identifyPrompt, readGuesses };
