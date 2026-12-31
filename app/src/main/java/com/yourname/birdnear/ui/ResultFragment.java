package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.BirdFacts;
import com.yourname.birdnear.data.SoundClips;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.databinding.FragmentResultBinding;
import com.yourname.birdnear.databinding.ItemGuessBinding;
import com.yourname.birdnear.ml.Guess;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;

/** Shows the closest birds after listening. The user picks one and saves it, or says "Not sure". */
public class ResultFragment extends Fragment {

    private static final String CHOSEN = "chosen";

    private final ClipPlayer player = new ClipPlayer();
    private final List<ItemGuessBinding> rows = new ArrayList<>();

    /** Which row is picked. The first one is the most likely bird. */
    private int chosen;

    public ResultFragment() {
        super(R.layout.fragment_result);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentResultBinding binding = FragmentResultBinding.bind(view);
        DetectViewModel viewModel =
                new ViewModelProvider(requireActivity()).get(DetectViewModel.class);
        Detection detection = viewModel.getDetection();
        if (detection == null) {
            // Android closed the app in the background, and the result is gone.
            goBack();
            return;
        }

        List<Guess> guesses = detection.guesses();
        boolean sure = guesses.get(0).confidence()
                >= new AppPreferences(requireContext()).getThreshold();
        boolean fromPhoto = detection.photo() != null;
        int title = fromPhoto ? R.string.result_photo : R.string.result_sure;
        binding.title.setText(detection.fromOnline() ? R.string.result_online
                : sure ? title : R.string.result_unsure);
        // Only when the phone itself is not sure is it worth asking the (paid) online AI.
        boolean canAsk = !sure && !detection.fromOnline() && Cloud.hasFunctions();
        binding.askOnlineButton.setVisibility(canAsk ? View.VISIBLE : View.GONE);
        binding.askOnlineButton.setOnClickListener(button -> viewModel.askOnline());
        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            boolean waiting = state == DetectViewModel.State.IDENTIFYING;
            binding.askOnlineButton.setEnabled(!waiting);
            binding.askOnlineButton.setText(waiting ? R.string.asking : R.string.ask_online);
            if (state == DetectViewModel.State.FOUND && viewModel.getDetection() != detection) {
                // Show the new guesses by opening this screen again.
                viewModel.resultWasShown();
                NavHostFragment.findNavController(this).navigate(R.id.action_result_again);
            } else if (state == DetectViewModel.State.FAILED
                    || state == DetectViewModel.State.NOTHING_FOUND) {
                viewModel.resultWasShown();
                Snackbar.make(view, state == DetectViewModel.State.FAILED
                        ? R.string.ask_failed : R.string.ask_nothing, Snackbar.LENGTH_LONG)
                        .setAnchorView(requireActivity().findViewById(R.id.bottom_bar)).show();
            }
        });
        binding.photo.setVisibility(fromPhoto ? View.VISIBLE : View.GONE);
        binding.photo.setImageBitmap(detection.photo());

        // Say which model gave the answer.
        binding.credit.setText(detection.fromOnline() ? R.string.online_credit
                : fromPhoto ? R.string.photo_credit : R.string.birdnet_credit);

        rows.clear();
        for (Guess guess : guesses) {
            addRow(binding, guess);
        }
        // Coming back from a bird's page there is no saved state, but the field still knows.
        choose(savedInstanceState == null ? chosen : savedInstanceState.getInt(CHOSEN, chosen));

        binding.saveButton.setOnClickListener(button -> {
            viewModel.save(guesses.get(chosen));
            Snackbar.make(view, R.string.saved, Snackbar.LENGTH_SHORT)
                    .setAnchorView(requireActivity().findViewById(R.id.bottom_bar)).show();
            goBack();
        });
        binding.notSureButton.setOnClickListener(button -> goBack());
    }

    private void addRow(FragmentResultBinding binding, Guess guess) {
        ItemGuessBinding row = ItemGuessBinding.inflate(
                LayoutInflater.from(requireContext()), binding.guesses, true);
        int position = rows.size();
        rows.add(row);

        String name = guess.species().getName(getString(R.string.language_code));
        String percent = NumberFormat.getPercentInstance().format(guess.confidence());
        row.birdName.setText(name);
        row.scientificName.setText(guess.species().scientificName);
        row.birdOfPrey.setVisibility(isBirdOfPrey(guess) ? View.VISIBLE : View.GONE);
        row.confidence.setText(percent);
        row.confidence.setContentDescription(getString(R.string.confidence_description, percent));
        row.confidenceBar.setProgress(Math.round(guess.confidence() * 100));
        row.playButton.setContentDescription(getString(R.string.play_sound_of, name));
        row.playButton.setVisibility(guess.sound() == null ? View.GONE : View.VISIBLE);
        row.playButton.setOnClickListener(button -> play(guess));
        row.infoButton.setContentDescription(getString(R.string.about_bird, name));
        row.infoButton.setOnClickListener(button -> BirdInfoFragment.open(
                NavHostFragment.findNavController(this), guess.species().speciesCode));
        row.getRoot().setOnClickListener(card -> choose(position));
    }

    private boolean isBirdOfPrey(Guess guess) {
        try {
            return BirdFacts.isBirdOfPrey(requireContext(), guess.species().speciesCode);
        } catch (IOException e) {
            Log.w("ResultFragment", "Could not read the facts about birds", e);
            return false;
        }
    }

    private void choose(int position) {
        chosen = position;
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).getRoot().setChecked(i == position);
        }
    }

    private void play(Guess guess) {
        try {
            player.play(new SoundClips(requireContext()).writePreview(guess.sound()));
        } catch (IOException e) {
            Log.w("ResultFragment", "Could not write the sound", e);
        }
    }

    private void goBack() {
        NavHostFragment.findNavController(this).popBackStack();
    }

    /** Remembers the picked row while the phone is turned. */
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(CHOSEN, chosen);
    }

    @Override
    public void onStop() {
        super.onStop();
        player.stop();
    }
}
