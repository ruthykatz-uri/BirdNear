package com.yourname.birdnear.ui;

import android.content.res.Resources;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.BirdFacts;

import java.time.Month;
import java.time.format.TextStyle;

/** Puts a bird's food and usual route into words. */
final class RouteText {

    private RouteText() {
    }

    static int kind(BirdFacts facts) {
        return switch (facts.kind()) {
            case BIRD_OF_PREY -> R.string.bird_of_prey;
            case HUNTER -> R.string.hunter;
            case OTHER -> R.string.not_bird_of_prey;
        };
    }

    static String food(Resources resources, BirdFacts facts) {
        return resources.getStringArray(R.array.foods)[facts.food()];
    }

    /** @param now the current month, from 1 to 12 */
    static String route(Resources resources, BirdFacts facts, int now) {
        boolean known = !facts.route().isEmpty();
        String text = resources.getString(switch (facts.travel()) {
            case UNKNOWN -> R.string.route_unknown;
            case STAYS -> R.string.route_stays;
            case SOME -> R.string.route_some;
            case MOST -> known ? R.string.route_most : R.string.route_most_unknown;
        });
        if (!known) {
            return text;
        }
        text += "\n" + month(resources, facts.north()) + "\n" + month(resources, facts.south());
        BirdFacts.Stop here = facts.in(now);
        if (here == null) {
            return text;
        }
        int direction = facts.direction(now);
        return text + "\n" + resources.getString(direction > 0 ? R.string.route_now_north
                : direction < 0 ? R.string.route_now_south : R.string.route_now,
                monthName(resources, now), region(resources, here));
    }

    private static String month(Resources resources, BirdFacts.Stop stop) {
        return resources.getString(R.string.route_month, monthName(resources, stop.month()),
                region(resources, stop));
    }

    static String monthName(Resources resources, int month) {
        return Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE,
                resources.getConfiguration().getLocales().get(0));
    }

    static String region(Resources resources, BirdFacts.Stop stop) {
        return resources.getStringArray(R.array.regions)[stop.region()];
    }
}
