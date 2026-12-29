package com.yourname.birdnear.data.remote;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.functions.FirebaseFunctions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * The two questions the app asks its own server, which holds the secret keys. The methods wait for
 * the internet, so call them on a background thread.
 */
public final class OnlineFunctions {

    /** A guess of the online AI. */
    public static class OnlineGuess {
        public final String scientificName;
        public final float confidence;

        OnlineGuess(String scientificName, float confidence) {
            this.scientificName = scientificName;
            this.confidence = confidence;
        }
    }

    /** A bird somebody reported to eBird. */
    public static class EbirdSighting {
        public String speciesCode;
        public String scientificName;
        public String name;
        public String place;
        /** As eBird writes it, such as "2026-12-29 14:05". */
        public String observedAt;
        public double lat;
        public double lng;
    }

    private OnlineFunctions() {
    }

    /**
     * @param kind "audio" for a WAV file, "image" for a JPEG
     * @param data the file, written as base64 text
     */
    public static List<OnlineGuess> identify(String kind, String data)
            throws ExecutionException, InterruptedException {
        Map<String, Object> question = new HashMap<>();
        question.put("kind", kind);
        question.put("data", data);
        List<OnlineGuess> guesses = new ArrayList<>();
        for (Map<?, ?> guess : call("identifyOnline", question, "guesses")) {
            guesses.add(new OnlineGuess((String) guess.get("scientificName"),
                    ((Number) guess.get("confidence")).floatValue()));
        }
        return guesses;
    }

    public static List<EbirdSighting> ebirdNearby(double lat, double lng, int radiusKm,
            String language) throws ExecutionException, InterruptedException {
        Map<String, Object> question = new HashMap<>();
        question.put("lat", lat);
        question.put("lng", lng);
        question.put("radiusKm", radiusKm);
        question.put("language", language);
        List<EbirdSighting> sightings = new ArrayList<>();
        for (Map<?, ?> found : call("ebirdNearby", question, "observations")) {
            EbirdSighting sighting = new EbirdSighting();
            sighting.speciesCode = (String) found.get("speciesCode");
            sighting.scientificName = (String) found.get("scientificName");
            sighting.name = (String) found.get("nameEn");
            sighting.place = (String) found.get("place");
            sighting.observedAt = (String) found.get("observedAt");
            sighting.lat = ((Number) found.get("lat")).doubleValue();
            sighting.lng = ((Number) found.get("lng")).doubleValue();
            sightings.add(sighting);
        }
        return sightings;
    }

    private static List<Map<?, ?>> call(String name, Object question, String listName)
            throws ExecutionException, InterruptedException {
        Tasks.await(Account.ensureSignedIn());
        Object answer = Tasks.await(
                FirebaseFunctions.getInstance().getHttpsCallable(name).call(question)).getData();
        List<Map<?, ?>> items = new ArrayList<>();
        Object list = answer instanceof Map ? ((Map<?, ?>) answer).get(listName) : null;
        if (list instanceof List) {
            for (Object item : (List<?>) list) {
                if (item instanceof Map) {
                    items.add((Map<?, ?>) item);
                }
            }
        }
        return items;
    }
}
