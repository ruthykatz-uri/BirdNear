package com.yourname.birdnear.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.animation.OvershootInterpolator;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.databinding.DialogRewardBinding;

import java.util.ArrayList;
import java.util.List;

/** The small party after a bird that brought something special. It makes no sound: birds are near. */
final class RewardDialog {

    private RewardDialog() {
    }

    /** False for a bird that only brought a few points, which a short message can say. */
    static boolean isWorthIt(Game.Reward reward) {
        return reward.isNewKind() || reward.isNewLevel() || !reward.badges().isEmpty()
                || !reward.goals().isEmpty();
    }

    /** @param openBird opens the page of the bird */
    static void show(Context context, SpeciesEntity bird, Game.Reward reward, Runnable openBird) {
        DialogRewardBinding binding =
                DialogRewardBinding.inflate(LayoutInflater.from(context));
        Game.State state = reward.after();
        binding.companion.setImageResource(GameLook.companion(state));
        binding.title.setText(reward.isNewKind() ? context.getString(R.string.reward_new)
                : reward.isNewLevel() ? context.getString(R.string.reward_level, state.level())
                : !reward.badges().isEmpty() ? context.getString(R.string.reward_badge)
                : context.getString(R.string.reward_goal));
        binding.name.setText(bird.getName(context.getString(R.string.language_code)));
        binding.lines.setText(String.join("\n", lines(context, reward)));
        binding.progress.setProgress(state.percentOfLevel());
        binding.next.setText(context.getString(R.string.recent_line,
                context.getString(R.string.game_level, state.level()),
                context.getString(R.string.game_next, state.pointsToNextLevel(),
                        state.level() + 1)));

        new MaterialAlertDialogBuilder(context)
                .setView(binding.getRoot())
                .setPositiveButton(R.string.reward_ok, null)
                .setNeutralButton(R.string.reward_meet, (dialog, which) -> openBird.run())
                .show();
        // Without animations in the phone's settings this is over at once.
        binding.companion.setScaleX(0.4f);
        binding.companion.setScaleY(0.4f);
        binding.companion.animate().scaleX(1).scaleY(1).setDuration(500)
                .setInterpolator(new OvershootInterpolator()).start();
    }

    private static List<String> lines(Context context, Game.Reward reward) {
        List<String> lines = new ArrayList<>();
        if (reward.isNewKind()) {
            lines.add(line(context, context.getString(R.string.reward_new_kind), Game.NEW_KIND));
        }
        if (reward.isNewPlace()) {
            lines.add(line(context, context.getString(R.string.reward_new_place), Game.NEW_PLACE));
        }
        String[] goals = context.getResources().getStringArray(R.array.goals);
        for (Game.Task task : reward.goals()) {
            lines.add(line(context, goals[task.ordinal()], Game.GOAL));
        }
        // What is left is a kind the user had already.
        int rest = reward.points() - (reward.isNewKind() ? Game.NEW_KIND : 0)
                - (reward.isNewPlace() ? Game.NEW_PLACE : 0) - reward.goals().size() * Game.GOAL;
        if (rest > 0) {
            lines.add(0, line(context, context.getString(R.string.reward_again), rest));
        }
        if (reward.isNewKind() && reward.isNewLevel()) {
            lines.add(context.getString(R.string.reward_level, reward.after().level()));
        }
        for (Badge badge : reward.badges()) {
            lines.add(context.getString(R.string.badge_earned, GameLook.name(context, badge)));
        }
        return lines;
    }

    private static String line(Context context, String what, int points) {
        return context.getString(R.string.reward_line, what, points);
    }
}
