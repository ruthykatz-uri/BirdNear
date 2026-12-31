package com.yourname.birdnear.ui;

import android.content.Context;

import androidx.annotation.DrawableRes;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.game.Game;

/** The pictures of the game, and the names of its badges. */
final class GameLook {

    /** The companion, in the order of {@link Game.State#stage}. */
    private static final int[] STAGES = {R.drawable.stage_1, R.drawable.stage_2,
            R.drawable.stage_3, R.drawable.stage_4, R.drawable.stage_5};

    private GameLook() {
    }

    @DrawableRes
    static int companion(Game.State state) {
        return STAGES[state.stage()];
    }

    @DrawableRes
    static int icon(Game.Task task) {
        return switch (task) {
            case NEW_PLACE -> R.drawable.ic_map;
            case TWO_BY_SOUND -> R.drawable.ic_mic;
            default -> R.drawable.ic_bird;
        };
    }

    static String name(Context context, Badge badge) {
        return badge == Badge.FIRST_BIRD ? context.getString(R.string.badge_first)
                : context.getString(switch (badge.of) {
                    case KINDS -> R.string.badge_kinds;
                    case PLACES -> R.string.badge_places;
                    case DAYS -> R.string.badge_days;
                }, badge.need);
    }
}
