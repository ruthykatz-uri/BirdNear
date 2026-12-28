package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.lifecycle.ViewModelProvider;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.PhotoFiles;
import com.yourname.birdnear.data.SoundClips;
import com.yourname.birdnear.databinding.FragmentSightingsBinding;

/** The third tab: the list of everything the user has found. */
public class SightingsFragment extends Fragment {

    private final ClipPlayer player = new ClipPlayer();

    public SightingsFragment() {
        super(R.layout.fragment_sightings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentSightingsBinding binding = FragmentSightingsBinding.bind(view);
        SightingAdapter adapter = new SightingAdapter(new SoundClips(requireContext()),
                new PhotoFiles(requireContext()), player::play,
                code -> BirdInfoFragment.open(NavHostFragment.findNavController(this), code));
        binding.sightingsList.setAdapter(adapter);

        SightingsViewModel viewModel = new ViewModelProvider(this).get(SightingsViewModel.class);

        // "observe" means: run this code now, and again every time the list in the database changes.
        // The part after the arrow is a lambda, a small method without a name.
        viewModel.getSightings().observe(getViewLifecycleOwner(), sightings -> {
            adapter.setSightings(sightings);
            binding.emptyState.setVisibility(sightings.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        player.stop();
    }
}
