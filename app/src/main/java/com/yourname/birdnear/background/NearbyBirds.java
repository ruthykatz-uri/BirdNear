package com.yourname.birdnear.background;

import com.yourname.birdnear.data.Distance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Picks which reported birds are worth a notification. */
final class NearbyBirds {

    private static final int MOST_ALERTS = 3;

    /** One report of a bird, from another user or from eBird. */
    static class Report {
        final String speciesCode;
        final String name;
        final double lat;
        final double lng;
        /** When the bird was seen, or 0 if the report does not say. */
        final long seenAt;

        Report(String speciesCode, String name, double lat, double lng) {
            this(speciesCode, name, lat, lng, 0);
        }

        Report(String speciesCode, String name, double lat, double lng, long seenAt) {
            this.speciesCode = speciesCode;
            this.name = name;
            this.lat = lat;
            this.lng = lng;
            this.seenAt = seenAt;
        }
    }

    private NearbyBirds() {
    }

    /**
     * @return the newest report for each species within the radius, at most three of them. Birds
     * in {@code wanted}, the user's "My alerts", come first.
     */
    static List<Report> pick(List<Report> reports, double lat, double lng, int radiusKm,
            Set<String> wanted) {
        Map<String, Report> bySpecies = new LinkedHashMap<>();
        for (Report report : reports) {
            if (Distance.km(lat, lng, report.lat, report.lng) <= radiusKm) {
                bySpecies.merge(report.speciesCode, report,
                        (old, next) -> next.seenAt > old.seenAt ? next : old);
            }
        }
        List<Report> picked = new ArrayList<>(bySpecies.values());
        picked.sort(Comparator.comparing((Report r) -> !wanted.contains(r.speciesCode)));
        return picked.subList(0, Math.min(MOST_ALERTS, picked.size()));
    }
}
