package com.yourname.birdnear.data;

import android.content.Context;

import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Whether a bird is a hunter, what it eats, and where birds of its kind usually are in every month.
 *
 * <p>It comes from facts.txt and routes.txt, which tools/make-bird-facts.py makes and explains.
 *
 * @param food   the place of its food in the list "foods" of strings.xml
 * @param route  twelve months, with null for a month that is not known, or an empty list when the
 *               route is not known at all
 */
public record BirdFacts(Kind kind, int food, Travel travel, List<Stop> route) {

    public enum Kind { BIRD_OF_PREY, HUNTER, OTHER }

    public enum Travel { UNKNOWN, STAYS, SOME, MOST }

    /**
     * The middle of the area where most travelling birds of this kind are in one month.
     *
     * @param region the place of its name in the list "regions" of strings.xml
     */
    public record Stop(int month, double lat, double lng, int region) {
    }

    /** From here on, the middle of a part of the world is too far away to say something about a place. */
    private static final int FAR = 45;
    /** Places closer than this from south to north, in degrees, count as the same end of a route. */
    private static final int ABOUT_THE_SAME = 3;

    /**
     * Call on a background thread.
     *
     * @param place where the user is, as {lat, lng}, or null. The same bird has other routes in America
     *              than in Europe.
     * @return null for an unknown code
     */
    @Nullable
    public static BirdFacts find(Context context, String speciesCode, @Nullable double[] place)
            throws IOException {
        String facts = line(context, "facts/facts.txt", speciesCode);
        return facts == null ? null
                : read(facts, line(context, "birdnet/routes.txt", speciesCode), place);
    }

    /** Whether this is a bird of prey, such as an eagle, a falcon, an owl or a vulture. */
    public static boolean isBirdOfPrey(Context context, String speciesCode) throws IOException {
        String facts = line(context, "facts/facts.txt", speciesCode);
        return facts != null && read(facts, null, null).kind == Kind.BIRD_OF_PREY;
    }

    @Nullable
    private static String line(Context context, String file, String speciesCode) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith(speciesCode + "|")) {
                    return line;
                }
            }
            return null;
        }
    }

    static BirdFacts read(String facts, @Nullable String routes, @Nullable double[] place) {
        String[] parts = facts.split("\\|");
        Kind kind = parts[1].equals("P") ? Kind.BIRD_OF_PREY
                : parts[1].equals("H") ? Kind.HUNTER : Kind.OTHER;
        return new BirdFacts(kind, Integer.parseInt(parts[2]),
                Travel.values()[Integer.parseInt(parts[3])],
                routes == null ? List.of() : readRoute(routes, place));
    }

    private static List<Stop> readRoute(String line, @Nullable double[] place) {
        String[] parts = line.split("\\|");
        // The first one is where the bird is most common.
        String chosen = parts[1];
        double nearest = FAR;
        for (int i = 1; place != null && i < parts.length; i++) {
            int middle = Integer.parseInt(parts[i].substring(0, parts[i].indexOf(':')));
            double away = Math.abs(Math.IEEEremainder(place[1] - middle, 360));
            if (away < nearest) {
                nearest = away;
                chosen = parts[i];
            }
        }
        String months = chosen.substring(chosen.indexOf(':') + 1);
        List<Stop> stops = new ArrayList<>();
        if (months.equals("?")) {
            return stops;
        }
        for (String month : months.split(";", -1)) {
            String[] numbers = month.split(",");
            stops.add(month.isEmpty() ? null : new Stop(stops.size() + 1,
                    Double.parseDouble(numbers[0]), Double.parseDouble(numbers[1]),
                    Integer.parseInt(numbers[2])));
        }
        return stops;
    }

    /** Where they are when they are farthest north. Only for a known route. */
    public Stop north() {
        return farthest(1, 7);
    }

    /** Where they are when they are farthest south. Only for a known route. */
    public Stop south() {
        return farthest(-1, 1);
    }

    /** They stay at the end of their route for months. Of those, the one closest to {@code middle}. */
    private Stop farthest(int sign, int middle) {
        double end = route.stream().filter(Objects::nonNull)
                .mapToDouble(stop -> stop.lat * sign).max().orElseThrow();
        return route.stream().filter(stop -> stop != null && stop.lat * sign >= end - ABOUT_THE_SAME)
                .min(Comparator.comparingDouble(
                        stop -> Math.abs(Math.IEEEremainder(stop.month - middle, 12)))).orElseThrow();
    }

    /** Where they are in a month from 1 to 12, or null if that is not known. */
    @Nullable
    public Stop in(int month) {
        return route.isEmpty() ? null : route.get(month - 1);
    }

    /** 1 if they usually fly north in this month, -1 for south, 0 if they stay or it is not known. */
    public int direction(int month) {
        Stop before = in((month + 10) % 12 + 1);
        Stop after = in(month % 12 + 1);
        if (before == null || after == null) {
            return 0;
        }
        double moved = after.lat - before.lat;
        double least = Math.max(5, (north().lat - south().lat) / 4);
        return Math.abs(moved) < least ? 0 : moved > 0 ? 1 : -1;
    }
}
