package com.yourname.birdnear.data.game;

import com.yourname.birdnear.data.Distance;
import com.yourname.birdnear.data.PublicPlace;
import com.yourname.birdnear.data.remote.SharedSighting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The birds on the game's map: what other people heard around the user in the last days.
 *
 * <p>Birds that people disturb or take are never here, not even with a blurred place: a game must not
 * send anybody to look for them.
 */
public final class Explore {

    public static final int DAYS = 7;
    private static final double SPREAD = 0.001;
    /** More than this would only cover the map. */
    static final int MOST = 30;

    /** @param isNew true if this kind is not in the user's collection yet */
    public record Nearby(SharedSighting sighting, double km, boolean isNew) {
    }

    private Explore() {
    }

    /**
     * Where a bird's pin stands. Shared places are rounded to squares of 1 km, so birds of one square
     * would cover each other. They are spread a little inside it, always the same way.
     */
    public static double[] pinPlace(SharedSighting sighting) {
        int code = 0;
        for (char letter : sighting.speciesCode.toCharArray()) {
            code = (code * 31 + letter) % 10007;
        }
        return new double[] {sighting.lat + (code % 7 - 3) * SPREAD,
                sighting.lng + (code / 7 % 7 - 3) * SPREAD};
    }

    /**
     * @param others shared sightings around the user, without the user's own
     * @param mine   the codes of the birds in the user's collection
     * @param here   the user's place as {lat, lng}
     * @return the newest one of every kind, new kinds first, the closest ones at the top
     */
    public static List<Nearby> find(List<SharedSighting> others, Set<String> mine, double[] here,
            long now) {
        Map<String, SharedSighting> newest = new HashMap<>();
        for (SharedSighting sighting : others) {
            if (sighting.lat == null || sighting.lng == null || sighting.hidden
                    || PublicPlace.isSensitive(sighting.speciesCode)
                    || sighting.timestamp < now - DAYS * 24L * 60 * 60 * 1000) {
                continue;
            }
            newest.merge(sighting.speciesCode, sighting,
                    (a, b) -> a.timestamp >= b.timestamp ? a : b);
        }
        List<Nearby> result = new ArrayList<>();
        for (SharedSighting sighting : newest.values()) {
            result.add(new Nearby(sighting,
                    Distance.km(here[0], here[1], sighting.lat, sighting.lng),
                    !mine.contains(sighting.speciesCode)));
        }
        result.sort(Comparator.comparing((Nearby nearby) -> !nearby.isNew)
                .thenComparingDouble(Nearby::km)
                .thenComparing(nearby -> nearby.sighting.speciesCode));
        return result.size() > MOST ? result.subList(0, MOST) : result;
    }
}
