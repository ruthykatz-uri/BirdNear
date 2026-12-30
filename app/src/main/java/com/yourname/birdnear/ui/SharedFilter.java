package com.yourname.birdnear.ui;

import androidx.annotation.Nullable;

import com.yourname.birdnear.data.Distance;
import com.yourname.birdnear.data.remote.SharedSighting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Picks which of the shared sightings a screen shows. */
final class SharedFilter {

    private SharedFilter() {
    }

    /** The sightings without the posts this user reported. */
    static List<SharedSighting> withoutReported(List<SharedSighting> all, Set<String> reported) {
        List<SharedSighting> result = new ArrayList<>(all);
        result.removeIf(sighting -> reported.contains(sighting.id));
        return result;
    }

    /**
     * The Alerts tab: what other users shared.
     *
     * @param myId the user who looks, or null when nobody is signed in yet
     * @param near {lat, lng} to show only sightings close to it, or null for everywhere
     */
    static List<SharedSighting> fromOthers(List<SharedSighting> all, @Nullable String myId,
            Set<String> reported, Set<String> blocked, @Nullable double[] near, int radiusKm) {
        List<SharedSighting> result = apply(withoutReported(all, reported), blocked, 0, near,
                radiusKm, "");
        result.removeIf(sighting -> myId != null && myId.equals(sighting.userId));
        return result;
    }

    /**
     * @param blocked users whose posts are left out
     * @param since   only sightings after this time
     * @param near    {lat, lng} to show only sightings close to it, or null for everywhere
     * @param search  part of a name, in any language, or "" for all birds
     */
    static List<SharedSighting> apply(List<SharedSighting> all, Set<String> blocked, long since,
            @Nullable double[] near, int radiusKm, String search) {
        String wanted = search.trim().toLowerCase(Locale.ROOT);
        List<SharedSighting> result = new ArrayList<>();
        for (SharedSighting sighting : all) {
            if (blocked.contains(sighting.userId) || sighting.timestamp < since) {
                continue;
            }
            if (near != null && (sighting.lat == null
                    || Distance.km(near[0], near[1], sighting.lat, sighting.lng) > radiusKm)) {
                continue;
            }
            if (!matches(wanted, sighting.nameEn, sighting.nameHe, sighting.scientificName)) {
                continue;
            }
            result.add(sighting);
        }
        return result;
    }

    /** True if one of the names contains the wanted text, which is already in small letters. */
    static boolean matches(String wanted, String... names) {
        if (wanted.isEmpty()) {
            return true;
        }
        for (String name : names) {
            if (name != null && name.toLowerCase(Locale.ROOT).contains(wanted)) {
                return true;
            }
        }
        return false;
    }
}
