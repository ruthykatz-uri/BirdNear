package com.yourname.birdnear.data;

import java.util.Set;

/**
 * Makes a place less exact before it is shown to other people.
 *
 * <p>Every public place is rounded to about one kilometre. Birds that people disturb or take, such as
 * eagles, vultures and large owls, are rounded to about ten kilometres, so nobody is led to a nest.
 */
public final class PublicPlace {

    /** eBird codes of birds whose place is blurred more. */
    private static final Set<String> SENSITIVE = Set.of(
            "eurgri1",  // Griffon vulture
            "cinvul1",  // Cinereous vulture
            "goleag",   // Golden eagle
            "impeag1",  // Eastern imperial eagle
            "whteag",   // White-tailed eagle
            "osprey",   // Osprey
            "perfal",   // Peregrine falcon
            "leskes1",  // Lesser kestrel
            "eueowl1",  // Eurasian eagle-owl
            "brfowl1"); // Brown fish owl

    private PublicPlace() {
    }

    public static double blur(double degrees, String speciesCode) {
        double steps = SENSITIVE.contains(speciesCode) ? 10 : 100;
        return Math.round(degrees * steps) / steps;
    }
}
