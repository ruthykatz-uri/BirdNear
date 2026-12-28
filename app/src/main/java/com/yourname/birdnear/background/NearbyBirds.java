package com.yourname.birdnear.background;

import com.yourname.birdnear.data.Distance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Picks which reported birds are worth a notification. */
final class NearbyBirds {

    private static final int MOST_ALERTS = 3;

    /** One report of a bird, from another user or from eBird. */
    static class Report {
        final String speciesCode;
        final String name;
        final double lat;
        final double lng;

        Report(String speciesCode, String name, double lat, double lng) {
            this.speciesCode = speciesCode;
            this.name = name;
            this.lat = lat;
            this.lng = lng;
        }
    }

    private NearbyBirds() {
    }

    /**
     * @return one report for each species within the radius, at most three of them
     */
    static List<Report> pick(List<Report> reports, double lat, double lng, int radiusKm) {
        Map<String, Report> bySpecies = new LinkedHashMap<>();
        for (Report report : reports) {
            if (Distance.km(lat, lng, report.lat, report.lng) <= radiusKm) {
                bySpecies.putIfAbsent(report.speciesCode, report);
            }
        }
        List<Report> picked = new ArrayList<>(bySpecies.values());
        return picked.subList(0, Math.min(MOST_ALERTS, picked.size()));
    }
}
