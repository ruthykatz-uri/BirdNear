package com.yourname.birdnear.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.PhotoFiles;
import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.LifeListEntry;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.databinding.FragmentGameBinding;
import com.yourname.birdnear.databinding.ItemBadgeBinding;
import com.yourname.birdnear.databinding.ItemFindBinding;
import com.yourname.birdnear.databinding.ItemGameTopBinding;
import com.yourname.birdnear.databinding.ItemGoalBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * The last tab, the game: the level, today's goals, birds to look for around here, the badges, and the
 * collection. {@link Game} has the rules.
 */
public class GameFragment extends Fragment {

    private static final int BIRDS_TO_FIND = 8;
    /** Wide enough for "White-spectacled" on one line. */
    private static final int CARD_WIDTH_DP = 130;

    private GameViewModel viewModel;
    @Nullable
    private ItemGameTopBinding top;
    @Nullable
    private Game.State state;
    @Nullable
    private List<SpeciesEntity> localBirds;

    public GameFragment() {
        super(R.layout.fragment_game);
    }

    /** The part above the cards. It scrolls with them, and there is only one. */
    private static class TopAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final View view;

        TopAdapter(View view) {
            this.view = view;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new RecyclerView.ViewHolder(view) { };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        }

        @Override
        public int getItemCount() {
            return 1;
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentGameBinding binding = FragmentGameBinding.bind(view);
        int columns = Math.max(2, (int) (getResources().getConfiguration().screenWidthDp
                / (CARD_WIDTH_DP * textScale())));
        GridLayoutManager grid = new GridLayoutManager(requireContext(), columns);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return position == 0 ? columns : 1;
            }
        });
        binding.cards.setLayoutManager(grid);
        top = ItemGameTopBinding.inflate(getLayoutInflater(), binding.cards, false);
        BirdCardAdapter cards = new BirdCardAdapter(new PhotoFiles(requireContext()), this::openBird);
        binding.cards.setAdapter(new ConcatAdapter(new TopAdapter(top.getRoot()), cards));
        top.howItWorks.setOnClickListener(button -> explain());

        viewModel = new ViewModelProvider(this).get(GameViewModel.class);
        viewModel.getState().observe(getViewLifecycleOwner(), newState -> {
            state = newState;
            showState(newState);
            showBirdsToFind();
        });
        viewModel.getCollection().observe(getViewLifecycleOwner(), birds -> {
            cards.show(birds);
            showCollectionNote(birds);
        });
        viewModel.getLocalBirds().observe(getViewLifecycleOwner(), birds -> {
            localBirds = birds;
            showBirdsToFind();
        });
        SafetyNotice.showOnce(requireContext(), () -> { });
    }

    @Override
    public void onStart() {
        super.onStart();
        viewModel.refresh();
        if (!viewModel.findLocalBirds() && top != null) {
            top.findNote.setText(R.string.find_need_place);
        }
    }

    private void showState(Game.State state) {
        top.companion.setImageResource(GameLook.companion(state));
        top.level.setText(getString(R.string.game_level, state.level()));
        top.stage.setText(getString(R.string.recent_line,
                getResources().getStringArray(R.array.stages)[state.stage()],
                getString(R.string.game_points, state.points())));
        top.progress.setProgress(state.percentOfLevel());
        top.next.setText(getString(R.string.game_next, state.pointsToNextLevel(),
                state.level() + 1));

        LayoutInflater inflater = getLayoutInflater();
        String[] texts = getResources().getStringArray(R.array.goals);
        top.goals.removeAllViews();
        for (Game.Goal goal : state.goals()) {
            ItemGoalBinding row = ItemGoalBinding.inflate(inflater, top.goals, true);
            row.icon.setImageResource(goal.isDone() ? R.drawable.ic_check
                    : GameLook.icon(goal.task()));
            row.goal.setText(texts[goal.task().ordinal()]);
            row.progress.setText(goal.isDone() ? getString(R.string.goal_done)
                    : goal.task() == Game.Task.NEW_PLACE && !mayUseLocation()
                            ? getString(R.string.goal_needs_place)
                            : getString(R.string.some_of, goal.have(), goal.task().need));
            row.points.setText(getString(R.string.plus_points, Game.GOAL));
            if (!goal.isDone()) { // Every goal begins with listening or taking a photo.
                row.getRoot().setOnClickListener(tapped -> requireActivity()
                        .<BottomNavigationView>findViewById(R.id.bottom_bar)
                        .setSelectedItemId(R.id.tab_detect));
            }
        }
        top.goalsDone.setVisibility(
                state.goalsDone() == state.goals().size() ? View.VISIBLE : View.GONE);

        top.badges.removeAllViews();
        for (Badge badge : Badge.values()) {
            showBadge(ItemBadgeBinding.inflate(inflater, top.badges, true), badge, state);
        }
    }

    private void showBadge(ItemBadgeBinding view, Badge badge, Game.State state) {
        int have = badge.have(state);
        boolean earned = have == badge.need;
        view.medal.setImageResource(switch (badge.of) {
            case KINDS -> R.drawable.ic_bird;
            case PLACES -> R.drawable.ic_map;
            case DAYS -> R.drawable.ic_sun;
        });
        view.medal.setEnabled(earned);
        view.getRoot().setAlpha(earned ? 1 : 0.75f);
        if (!earned) {
            view.medal.setImageTintList(ContextCompat.getColorStateList(requireContext(),
                    R.color.badge_locked));
        }
        String label = badge == Badge.FIRST_BIRD ? getString(R.string.badge_first)
                : getString(switch (badge.of) {
                    case KINDS -> R.string.badge_kinds;
                    case PLACES -> R.string.badge_places;
                    case DAYS -> R.string.badge_days;
                }, badge.need);
        view.label.setText(label);
        view.progress.setText(earned ? "" : getString(R.string.some_of, have, badge.need));
        view.getRoot().setContentDescription(earned ? getString(R.string.badge_earned, label)
                : getString(R.string.badge_locked, label, have, badge.need));
    }

    private void showBirdsToFind() {
        if (top == null || state == null || localBirds == null) {
            return;
        }
        top.find.removeAllViews();
        for (SpeciesEntity bird : localBirds) {
            if (!state.kinds().contains(bird.speciesCode)
                    && top.find.getChildCount() < BIRDS_TO_FIND) {
                ItemFindBinding card = ItemFindBinding.inflate(getLayoutInflater(), top.find, true);
                ViewGroup.LayoutParams size = card.getRoot().getLayoutParams();
                size.width = Math.round(size.width * textScale());
                card.name.setText(bird.getName(getString(R.string.language_code)));
                card.getRoot().setOnClickListener(tapped -> openBird(bird.speciesCode));
            }
        }
        boolean none = top.find.getChildCount() == 0;
        top.findRow.setVisibility(none ? View.GONE : View.VISIBLE);
        top.findNote.setText(none ? R.string.find_all : R.string.find_note);
    }

    /** Large text gets wider cards, so that long names are not cut in the middle of a word. */
    private float textScale() {
        return Math.max(1, getResources().getConfiguration().fontScale);
    }

    private void showCollectionNote(List<LifeListEntry> birds) {
        if (birds.isEmpty()) {
            top.collectionNote.setText(R.string.collection_empty);
            return;
        }
        List<String> note = new ArrayList<>();
        note.add(getResources().getQuantityString(R.plurals.species_count, birds.size(),
                birds.size()) + ".");
        // Pictures from Wikipedia need the name of who made them. The bird's page has it.
        if (birds.stream().anyMatch(bird -> bird.imageUrl != null && bird.photoId == null)) {
            note.add(getString(R.string.collection_credit));
        }
        if (birds.stream().anyMatch(bird -> bird.imageUrl == null && bird.photoId == null)) {
            note.add(getString(R.string.collection_note));
        }
        top.collectionNote.setText(String.join(" ", note));
    }

    private void explain() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.how_it_works)
                .setMessage(getString(R.string.how_it_works_text, Game.NEW_KIND, Game.SEEN_AGAIN,
                        Game.NEW_PLACE, Game.GOAL) + "\n\n" + getString(R.string.safety_title) + "\n"
                        + getString(R.string.safety_text))
                .setPositiveButton(R.string.got_it, null)
                .show();
    }

    private void openBird(String speciesCode) {
        BirdInfoFragment.open(NavHostFragment.findNavController(this), speciesCode);
    }

    private boolean mayUseLocation() {
        return ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        top = null;
    }
}
