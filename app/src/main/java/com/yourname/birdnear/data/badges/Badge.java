package com.yourname.birdnear.data.badges;

import java.util.ArrayList;
import java.util.List;

/**
 * The badges, built into the app. Each one is earned by finding a number of different species.
 *
 * <p>An "enum" is a fixed list of choices.
 */
public enum Badge {
    FIRST_BIRD(1),
    FIVE_SPECIES(5),
    TEN_SPECIES(10),
    TWENTY_FIVE_SPECIES(25),
    FIFTY_SPECIES(50),
    HUNDRED_SPECIES(100);

    /** How many different species are needed. */
    public final int species;

    Badge(int species) {
        this.species = species;
    }

    public static List<Badge> earned(int speciesCount) {
        List<Badge> earned = new ArrayList<>();
        for (Badge badge : values()) {
            if (speciesCount >= badge.species) {
                earned.add(badge);
            }
        }
        return earned;
    }
}
