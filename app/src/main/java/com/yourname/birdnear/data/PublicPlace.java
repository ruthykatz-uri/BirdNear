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
            "brfowl1",  // Brown fish owl
            "spaeag1",  // Spanish eagle
            "steeag1",  // Steppe eagle
            "grseag1",  // Greater spotted eagle
            "leseag1",  // Lesser spotted eagle
            "stseag",   // Steller's sea eagle
            "hareag1",  // Harpy eagle
            "grpeag1",  // Philippine eagle
            "gyrfal",   // Gyrfalcon
            "redkit1",  // Red kite
            "norgos",   // Northern goshawk
            "norhar1",  // Hen harrier
            "snoowl1",  // Snowy owl
            "grgowl",   // Great grey owl
            "spoowl",   // Spotted owl
            "blfowl1",  // Blakiston's fish owl
            "waldra1",  // Northern bald ibis
            "blasto1",  // Black stork
            "whocra",   // Whooping crane
            "reccra1",  // Red-crowned crane
            "grccra1",  // Grey crowned crane
            "litbus1",  // Little bustard
            "wescap1",  // Western capercaillie
            "corcra",   // Corn crake
            "hyamac1",  // Hyacinth macaw
            "bltmac1",  // Blue-throated macaw
            "palcoc1",  // Palm cockatoo
            "yehpar",   // Yellow-headed parrot
            "grepar",   // Grey parrot
            "sthbul1"); // Straw-headed bulbul

    private PublicPlace() {
    }

    /** True for a bird that people disturb or take. The game never leads anybody to one. */
    public static boolean isSensitive(String speciesCode) {
        return SENSITIVE.contains(speciesCode);
    }

    public static double blur(double degrees, String speciesCode) {
        double steps = isSensitive(speciesCode) ? 10 : 100;
        return Math.round(degrees * steps) / steps;
    }
}
