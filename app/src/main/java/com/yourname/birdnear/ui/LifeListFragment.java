package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.local.LifeListEntry;
import com.yourname.birdnear.databinding.FragmentLifeListBinding;
import com.yourname.birdnear.databinding.ItemLifeBinding;

import java.util.List;

/** The fourth tab: how many species the user found, the badges, and the species themselves. */
public class LifeListFragment extends Fragment {

    public LifeListFragment() {
        super(R.layout.fragment_life_list);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentLifeListBinding binding = FragmentLifeListBinding.bind(view);
        new ViewModelProvider(this).get(LifeListViewModel.class).getSpecies()
                .observe(getViewLifecycleOwner(), species -> show(binding, species));
    }

    private void show(FragmentLifeListBinding binding, List<LifeListEntry> species) {
        boolean empty = species.isEmpty();
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(empty ? View.GONE : View.VISIBLE);

        binding.count.setText(getResources()
                .getQuantityString(R.plurals.species_count, species.size(), species.size()));

        binding.badges.removeAllViews();
        for (Badge badge : Badge.values()) {
            Chip chip = new Chip(requireContext());
            chip.setText(badge.species == 1 ? getString(R.string.badge_first)
                    : getString(R.string.badge_species, badge.species));
            boolean earned = species.size() >= badge.species;
            // A badge that is not earned yet is pale, and says so to screen readers.
            chip.setEnabled(earned);
            chip.setContentDescription(getString(
                    earned ? R.string.badge_earned : R.string.badge_locked, chip.getText()));
            if (earned) {
                chip.setChipIconResource(R.drawable.ic_trophy);
                chip.setChipIconTintResource(R.color.badge_icon);
            }
            binding.badges.addView(chip);
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        binding.species.removeAllViews();
        for (LifeListEntry entry : species) {
            ItemLifeBinding row = ItemLifeBinding.inflate(inflater, binding.species, true);
            row.birdName.setText(entry.getName(getString(R.string.language_code)));
            String date = DateUtils.formatDateTime(requireContext(), entry.firstSeen,
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR);
            row.details.setText(getResources().getQuantityString(
                    R.plurals.first_seen, entry.times, date, entry.times));
            row.getRoot().setOnClickListener(tapped -> BirdInfoFragment.open(
                    NavHostFragment.findNavController(this), entry.speciesCode));
        }
    }
}
