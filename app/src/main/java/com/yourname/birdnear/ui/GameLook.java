package com.yourname.birdnear.ui;

import androidx.annotation.DrawableRes;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.game.Game;

/** The pictures of the game. */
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
}
