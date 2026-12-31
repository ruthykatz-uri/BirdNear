package com.yourname.birdnear.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.google.android.material.snackbar.Snackbar;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.BirdFacts;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.databinding.FragmentBirdInfoBinding;

import java.time.LocalDate;

/** A page about one bird: picture, names, food, usual route, a short text and its song. */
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
        viewModel.isInAlerts(code).observe(getViewLifecycleOwner(), on -> {
            binding.alertButton.setText(on ? R.string.in_alerts : R.string.add_alert);
            binding.alertButton.setTag(on);
        });
        binding.alertButton.setOnClickListener(button -> {
            BirdInfoViewModel.Page page = viewModel.getPage().getValue();
            if (page != null && page.bird() != null) {
                viewModel.setInAlerts(page.bird(), !Boolean.TRUE.equals(button.getTag()));
            }
        });
        binding.retryButton.setOnClickListener(button -> viewModel.retry());
        binding.shareButton.setOnClickListener(button -> share(viewModel.getPage().getValue()));
        viewModel.getFacts().observe(getViewLifecycleOwner(), facts -> showFacts(binding, facts));
        binding.routeButton.setOnClickListener(button ->
                RouteFragment.open(NavHostFragment.findNavController(this), code));
        viewModel.loadFacts(code);
        viewModel.load(code);
    }

    private void show(FragmentBirdInfoBinding binding, BirdInfoViewModel.Page page) {
        SpeciesEntity bird = page.bird();
        binding.progress.setVisibility(page.loading() ? View.VISIBLE : View.GONE);
        if (bird == null) {
            binding.description.setText(R.string.no_text);
            return;
        }
        binding.alertButton.setVisibility(View.VISIBLE);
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
            linkToSource(binding.imageCredit, bird.imageUrl);
        }

        boolean hasSound = bird.soundUrl != null;
        binding.soundButton.setVisibility(hasSound ? View.VISIBLE : View.GONE);
        binding.soundCredit.setVisibility(hasSound ? View.VISIBLE : View.GONE);
        if (hasSound) {
            binding.soundButton.setOnClickListener(button -> player.play(bird.soundUrl,
                    () -> Snackbar.make(button, R.string.action_failed, Snackbar.LENGTH_LONG)
                            .show()));
            binding.soundCredit.setText(getString(R.string.sound_by, bird.soundCredit));
            linkToSource(binding.soundCredit, bird.soundUrl);
        }
        binding.textCredit.setVisibility(text != null ? View.VISIBLE : View.GONE);
        binding.retryButton.setVisibility(
                page.offline() && text == null ? View.VISIBLE : View.GONE);
    }

    private void showFacts(FragmentBirdInfoBinding binding, BirdFacts facts) {
        binding.facts.setVisibility(View.VISIBLE);
        binding.kind.setText(RouteText.kind(facts));
        binding.food.setText(RouteText.food(getResources(), facts));
        binding.usualRoute.setText(
                RouteText.route(getResources(), facts, LocalDate.now().getMonthValue()));
        int known = facts.route().isEmpty() ? View.GONE : View.VISIBLE;
        binding.routeButton.setVisibility(known);
        binding.routeNote.setVisibility(known);
    }

    /** The licences ask for a way to the original: its page on Wikimedia Commons. */
    private void linkToSource(TextView credit, String fileUrl) {
        String page = CommonsPage.of(fileUrl);
        if (page == null) {
            return;
        }
        credit.setPaintFlags(credit.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        credit.setOnClickListener(view -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(page)));
            } catch (ActivityNotFoundException e) {
                Snackbar.make(view, R.string.action_failed, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    /** Sends the bird's names to any app the user picks. */
    private void share(@Nullable BirdInfoViewModel.Page page) {
        if (page == null || page.bird() == null) {
            return;
        }
        SpeciesEntity bird = page.bird();
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
                Intent.EXTRA_TEXT, getString(R.string.share_text,
                        bird.getName(getString(R.string.language_code)), bird.scientificName));
        startActivity(Intent.createChooser(send, null));
    }

    @Override
    public void onStop() {
        super.onStop();
        player.stop();
    }
}
