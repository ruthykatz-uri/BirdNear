package com.yourname.birdnear.data.badges;

import com.yourname.birdnear.data.game.Game;

/**
 * The badges, built into the app.
 *
 * <p>An "enum" is a fixed list of choices.
 */
public enum Badge {
    FIRST_BIRD(Of.KINDS, 1),
    FIVE_KINDS(Of.KINDS, 5),
    TEN_KINDS(Of.KINDS, 10),
    TWENTY_FIVE_KINDS(Of.KINDS, 25),
    FIFTY_KINDS(Of.KINDS, 50),
    HUNDRED_KINDS(Of.KINDS, 100),
    THREE_PLACES(Of.PLACES, 3),
    TEN_PLACES(Of.PLACES, 10),
    TWENTY_FIVE_PLACES(Of.PLACES, 25),
    THREE_DAYS(Of.DAYS, 3),
    TEN_DAYS(Of.DAYS, 10),
    THIRTY_DAYS(Of.DAYS, 30);

    /** What a badge counts: kinds of birds, places of about 1 km, or days with a bird. */
    public enum Of { KINDS, PLACES, DAYS }

    public final Of of;
    /** How many are needed. */
    public final int need;

    Badge(Of of, int need) {
        this.of = of;
        this.need = need;
    }

    /** How many the user has, never more than needed. */
    public int have(Game.State state) {
        return Math.min(need, switch (of) {
            case KINDS -> state.kinds().size();
            case PLACES -> state.places().size();
            case DAYS -> state.days();
        });
    }

    public boolean isEarned(Game.State state) {
        return have(state) == need;
    }
}
