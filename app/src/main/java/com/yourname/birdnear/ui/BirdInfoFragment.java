package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;

import com.bumptech.glide.Glide;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.databinding.FragmentBirdInfoBinding;

/** A page about one bird: picture, names, a short text and its song. */
public class BirdInfoFragment extends Fragment {

    private static final String SPECIES_CODE = "speciesCode";

    private final ClipPlayer player = new ClipPlayer();

    public BirdInfoFragment() {
        super(R.layout.fragment_bird_info);
    }

    /** Opens the page of a bird on top of the current screen. */
    static void open(NavController navController, String speciesCode) {
        Bundle arguments = new Bundle();
        arguments.putString(SPECIES_CODE, speciesCode);
        navController.navigate(R.id.bird_info, arguments);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentBirdInfoBinding binding = FragmentBirdInfoBinding.bind(view);
        BirdInfoViewModel viewModel = new ViewModelProvider(this).get(BirdInfoViewModel.class);
        String code = requireArguments().getString(SPECIES_CODE, "");

        viewModel.getPage().observe(getViewLifecycleOwner(), page -> show(binding, page));
        viewModel.getSightingCount(code).observe(getViewLifecycleOwner(), count -> {
            binding.yourSightings.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
            binding.yourSightings.setText(getResources()
                    .getQuantityString(R.plurals.your_sightings, count, count));
        });
        viewModel.load(code);
    }

    private void show(FragmentBirdInfoBinding binding, BirdInfoViewModel.Page page) {
        SpeciesEntity bird = page.bird();
        binding.progress.setVisibility(page.loading() ? View.VISIBLE : View.GONE);
        if (bird == null) {
            binding.description.setText(R.string.no_text);
            return;
        }
        boolean hebrew = getString(R.string.language_code).equals("he");
        String name = bird.getName(getString(R.string.language_code));
        binding.birdName.setText(name);
        String other = hebrew ? bird.nameEn : bird.nameHe;
        binding.otherName.setText(other);
        binding.otherName.setVisibility(
                other == null || other.equals(name) ? View.GONE : View.VISIBLE);
        binding.scientificName.setText(bird.scientificName);

        String text = hebrew && bird.descriptionHe != null ? bird.descriptionHe : bird.description;
        if (text != null) {
            binding.description.setText(text);
        } else if (page.offline()) {
            binding.description.setText(R.string.text_offline);
        } else {
            binding.description.setText(page.loading() ? R.string.loading : R.string.no_text);
        }

        boolean hasImage = bird.imageUrl != null;
        binding.picture.setVisibility(hasImage ? View.VISIBLE : View.GONE);
        binding.imageCredit.setVisibility(hasImage ? View.VISIBLE : View.GONE);
        if (hasImage) {
            binding.picture.setContentDescription(getString(R.string.photo_of, name));
            Glide.with(this).load(bird.imageUrl).into(binding.picture);
            binding.imageCredit.setText(getString(R.string.picture_by, bird.imageCredit));
        }

        boolean hasSound = bird.soundUrl != null;
        binding.soundButton.setVisibility(hasSound ? View.VISIBLE : View.GONE);
        binding.soundCredit.setVisibility(hasSound ? View.VISIBLE : View.GONE);
        if (hasSound) {
            binding.soundButton.setOnClickListener(button -> player.play(bird.soundUrl));
            binding.soundCredit.setText(getString(R.string.sound_by, bird.soundCredit));
        }
        binding.textCredit.setVisibility(text != null ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onStop() {
        super.onStop();
        player.stop();
    }
}
