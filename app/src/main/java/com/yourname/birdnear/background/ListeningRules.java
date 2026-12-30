package com.yourname.birdnear.background;

import java.util.HashMap;
import java.util.Map;

/** The decisions of always-on listening, apart from Android, so that they can be tested. */
final class ListeningRules {

    /** It listens for 3 seconds out of every 10, to save the battery. */
    static final long PAUSE_MILLIS = 7_000;

    /**
     * Nobody looks at what is heard in the background before it is saved, so it has to be surer than
     * on the screen: plain hiss can score just over one half.
     */
    static final float LEAST_SURE_TO_SAVE = 0.6f;

    static final int LOWEST_BATTERY_PERCENT = 20;

    /** A bird that keeps singing is saved once an hour, not every 10 seconds. */
    private static final long SAME_BIRD_AGAIN = 60L * 60 * 1000;

    private final Map<String, Long> lastSaved = new HashMap<>();

    static boolean batteryIsTooLow(int percent, boolean charging) {
        return !charging && percent < LOWEST_BATTERY_PERCENT;
    }

    /**
     * True if this hour is inside the chosen hours. From 6 to 20 means 06:00 up to 20:00. The hours
     * may pass midnight, such as from 22 to 5. Two equal hours mean the whole day.
     */
    static boolean isListeningHour(int hour, int from, int to) {
        if (from == to) {
            return true;
        }
        return from < to ? hour >= from && hour < to : hour >= from || hour < to;
    }

    /** True if this bird should be saved now. It then remembers that it was. */
    boolean shouldSave(String speciesCode, long now) {
        Long last = lastSaved.get(speciesCode);
        if (last != null && now - last < SAME_BIRD_AGAIN) {
            return false;
        }
        lastSaved.put(speciesCode, now);
        return true;
    }
}
