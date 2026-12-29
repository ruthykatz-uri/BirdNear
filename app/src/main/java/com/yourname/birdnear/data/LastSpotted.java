package com.yourname.birdnear.data;

import androidx.annotation.Nullable;

import com.yourname.birdnear.data.local.AlertBird;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.remote.SharedSighting;

import java.util.ArrayList;
import java.util.List;

/**
 * For every bird in "My alerts", finds the newest place it was seen: in the alert itself, in the
 * user's own sightings, or in what others shared.
 */
public final class LastSpotted {

    /** A bird and the newest place known for it. */
    public static class Spot {
        public final AlertBird bird;
        /** Null if the bird was never reported with a place. */
        @Nullable
        public final Double lat;
        @Nullable
        public final Double lng;
        public final long seenAt;

        Spot(AlertBird bird, @Nullable Double lat, @Nullable Double lng, long seenAt) {
            this.bird = bird;
            this.lat = lat;
            this.lng = lng;
            this.seenAt = seenAt;
        }
    }

    private LastSpotted() {
    }

    /** @return the birds with a place first, the most recently seen at the top */
    public static List<Spot> find(List<AlertBird> birds, List<SightingWithSpecies> own,
            List<SharedSighting> others) {
        List<Spot> spots = new ArrayList<>();
        for (AlertBird bird : birds) {
            Spot best = new Spot(bird, bird.lat, bird.lng, bird.lat == null ? 0 : bird.seenAt);
            for (SightingWithSpecies item : own) {
                if (bird.speciesCode.equals(item.sighting.speciesCode)) {
                    best = newer(best, item.sighting.lat, item.sighting.lng,
                            item.sighting.timestamp);
                }
            }
            for (SharedSighting sighting : others) {
                if (bird.speciesCode.equals(sighting.speciesCode)) {
                    best = newer(best, sighting.lat, sighting.lng, sighting.timestamp);
                }
            }
            spots.add(best);
        }
        spots.sort((a, b) -> Long.compare(b.seenAt, a.seenAt));
        return spots;
    }

    private static Spot newer(Spot best, @Nullable Double lat, @Nullable Double lng, long time) {
        if (lat == null || lng == null || best.lat != null && time <= best.seenAt) {
            return best;
        }
        return new Spot(best.bird, lat, lng, time);
    }
}
