package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.PhotoFiles;
import com.yourname.birdnear.data.SoundClips;
import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.databinding.FragmentSightingsBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Sightings tab: the user's own sightings, those near them, and those of the whole world. */
public class SightingsFragment extends Fragment {

    private static final int MINE = 0;
    private static final int NEAR = 1;

    private static final String TAB = "tab";

    private final ClipPlayer player = new ClipPlayer();

    private FragmentSightingsBinding binding;
    private SightingAdapter mine;
    private SharedAdapter shared;
    private List<SightingWithSpecies> own = List.of();
    private List<SharedSighting> everyone = List.of();
    private int tab;

    public SightingsFragment() {
        super(R.layout.fragment_sightings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentSightingsBinding.bind(view);
        mine = new SightingAdapter(new SoundClips(requireContext()),
                new PhotoFiles(requireContext()), player::play,
                code -> BirdInfoFragment.open(NavHostFragment.findNavController(this), code),
                this::askToDelete);
        shared = new SharedAdapter(sighting ->
                SightingDetails.show(this, sighting, player, this::update));
        if (savedInstanceState != null) {
            tab = savedInstanceState.getInt(TAB);
        }

        TabLayout.Tab selected = binding.tabs.getTabAt(tab);
        if (selected != null) {
            selected.select();
        }
        binding.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab chosen) {
                tab = chosen.getPosition();
                update();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab chosen) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab chosen) {
            }
        });
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                update();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // "observe" means: run this code now, and again every time the list in the database changes.
        // The part after the arrow is a lambda, a small method without a name.
        new ViewModelProvider(this).get(SightingsViewModel.class).getSightings()
                .observe(getViewLifecycleOwner(), sightings -> {
                    own = sightings;
                    update();
                });
        new ViewModelProvider(this).get(SharedViewModel.class).getNewest()
                .observe(getViewLifecycleOwner(), sightings -> {
                    everyone = sightings;
                    update();
                });
        update();
    }

    private void askToDelete(SightingEntity sighting) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_sighting)
                .setMessage(R.string.delete_sighting_text)
                .setPositiveButton(R.string.delete, (dialog, which) ->
                        new ViewModelProvider(this).get(SightingsViewModel.class).delete(sighting))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Fills the list for the chosen tab and search text. */
    private void update() {
        if (binding == null) {
            return;
        }
        String search = binding.search.getText() == null ? ""
                : binding.search.getText().toString();
        boolean empty;
        int title = R.string.sightings_empty_title;
        int text = R.string.sightings_empty_text;
        if (tab == MINE) {
            List<SightingWithSpecies> matching = new ArrayList<>();
            String wanted = search.trim().toLowerCase(Locale.ROOT);
            for (SightingWithSpecies item : own) {
                if (SharedFilter.matches(wanted, item.getBirdName("en"), item.getBirdName("he"),
                        item.sighting.scientificName)) {
                    matching.add(item);
                }
            }
            setAdapter(mine);
            mine.setSightings(matching);
            empty = matching.isEmpty();
        } else {
            AppPreferences preferences = new AppPreferences(requireContext());
            double[] place = preferences.getLastPlace();
            boolean nearOnly = tab == NEAR;
            List<SharedSighting> matching = nearOnly && place == null ? List.of()
                    : SharedFilter.apply(SharedFilter.withoutReported(everyone,
                            preferences.getReportedPosts()), preferences.getBlockedUsers(), 0,
                            nearOnly ? place : null, preferences.getAlertRadiusKm(), search);
            setAdapter(shared);
            shared.setSightings(matching);
            empty = matching.isEmpty();
            title = R.string.shared_empty_title;
            text = !Cloud.isConfigured() ? R.string.online_not_set_up
                    : nearOnly && place == null ? R.string.need_place : R.string.shared_empty_text;
        }
        if (empty && !search.trim().isEmpty()) {
            title = R.string.no_match;
        }
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.emptyTitle.setText(title);
        binding.emptyText.setText(text);
    }

    private void setAdapter(androidx.recyclerview.widget.RecyclerView.Adapter<?> adapter) {
        if (binding.sightingsList.getAdapter() != adapter) {
            binding.sightingsList.setAdapter(adapter);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(TAB, tab);
    }

    @Override
    public void onStop() {
        super.onStop();
        player.stop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
