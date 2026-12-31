package com.yourname.birdnear.ui;

import android.Manifest;
import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;
import com.yourname.birdnear.R;
import com.yourname.birdnear.background.ListeningService;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.databinding.FragmentDetectBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The first tab, with the Listen button. The Camera button arrives in week 3.
 *
 * <p>A fragment is a part of a screen. The five tabs are five fragments inside MainActivity.
 */
public class DetectFragment extends Fragment {

    private DetectViewModel viewModel;
    private GameViewModel game;

    /** The message about the microphone, while it is on screen. */
    @Nullable
    private Snackbar microphoneMessage;

    /** Asks for the microphone, if the user did not allow it in the welcome screens. */
    private final ActivityResultLauncher<String> microphoneQuestion = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> {
                if (allowed) {
                    listen();
                } else {
                    explainMicrophone();
                }
            });

    private final ActivityResultLauncher<String> notificationQuestion = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> { });

    private final List<Animator> pulses = new ArrayList<>();

    public DetectFragment() {
        super(R.layout.fragment_detect);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentDetectBinding binding = FragmentDetectBinding.bind(view);
        // "requireActivity()" makes this the same object that ResultFragment gets.
        viewModel = new ViewModelProvider(requireActivity()).get(DetectViewModel.class);

        binding.listenButton.setOnClickListener(button -> {
            if (viewModel.getState().getValue() == DetectViewModel.State.LISTENING) {
                viewModel.stopListening();
            } else {
                listen();
            }
        });
        binding.cameraButton.setOnClickListener(button -> {
            viewModel.cancelListening();
            NavHostFragment.findNavController(this).navigate(R.id.camera);
        });
        if (binding.recent != null) { // There is no room for the list when the phone lies sideways.
            showRecent(binding.recent);
        }
        ListeningService.isRunning().observe(getViewLifecycleOwner(), running -> {
            binding.alwaysListen.setChecked(running);
        });
        binding.alwaysListen.setOnClickListener(toggle -> {
            if (binding.alwaysListen.isChecked()) {
                startAlwaysListening();
            } else {
                ListeningService.stop(requireContext());
            }
        });
        viewModel.getLevel().observe(getViewLifecycleOwner(), binding.soundWave::addLevel);
        viewModel.getState().observe(getViewLifecycleOwner(), state -> show(binding, state));
        viewModel.getSaved().observe(getViewLifecycleOwner(), this::celebrate);

        game = new ViewModelProvider(this).get(GameViewModel.class);
        if (binding.gameCard != null) { // There is no room for it when the phone lies sideways.
            binding.gameCard.setOnClickListener(card -> requireActivity()
                    .<BottomNavigationView>findViewById(R.id.bottom_bar)
                    .setSelectedItemId(R.id.tab_game));
            game.getState().observe(getViewLifecycleOwner(), state -> {
                binding.companion.setImageResource(GameLook.companion(state));
                binding.level.setText(getString(R.string.recent_line,
                        getString(R.string.game_level, state.level()),
                        getResources().getStringArray(R.array.stages)[state.stage()]));
                binding.goals.setText(getString(R.string.game_card, state.goalsDone(),
                        state.goals().size()));
            });
        }
    }

    /** Tells what a saved bird brought: with a window for something special, or in one line. */
    private void celebrate(@Nullable DetectViewModel.Saved saved) {
        if (saved == null) {
            return;
        }
        viewModel.savedWasShown();
        if (RewardDialog.isWorthIt(saved.reward())) {
            RewardDialog.show(requireContext(), saved.bird(), saved.reward(), () -> {
                if (isAdded()) {
                    BirdInfoFragment.open(NavHostFragment.findNavController(this),
                            saved.bird().speciesCode);
                }
            });
        } else {
            int points = saved.reward().points();
            Snackbar.make(requireView(), points > 0 ? getString(R.string.saved_points, points)
                            : getString(R.string.saved), Snackbar.LENGTH_SHORT)
                    .setAnchorView(requireActivity().findViewById(R.id.bottom_bar)).show();
        }
    }

    private void show(FragmentDetectBinding binding, DetectViewModel.State state) {
        boolean listening = state == DetectViewModel.State.LISTENING;
        binding.title.setText(listening ? R.string.listening_title : R.string.detect_title);
        binding.text.setText(listening ? R.string.listening_text : R.string.detect_text);
        binding.listenButton.setImageResource(listening ? R.drawable.ic_stop : R.drawable.ic_mic);
        binding.listenButton.setContentDescription(
                getString(listening ? R.string.stop_button : R.string.listen_button));
        // Invisible, unlike gone, keeps the space, so the button does not jump.
        binding.soundWave.setVisibility(listening ? View.VISIBLE : View.INVISIBLE);
        binding.getRoot().setKeepScreenOn(listening);
        pulse(listening, binding.ringOne, binding.ringTwo);
        if (!listening) {
            binding.soundWave.clear();
        }

        switch (state) {
            case FOUND -> {
                viewModel.resultWasShown();
                // A short buzz, so a user who is looking at the bird knows there is an answer.
                binding.listenButton.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                NavHostFragment.findNavController(this).navigate(R.id.result);
            }
            case NOTHING_FOUND -> {
                viewModel.resultWasShown();
                message(R.string.nothing_found).show();
            }
            case FAILED -> {
                viewModel.resultWasShown();
                message(R.string.listening_failed).show();
            }
            default -> { }
        }
    }

    /** Starts or stops the two rings around the button. */
    private void pulse(boolean on, View... rings) {
        for (Animator animator : pulses) {
            animator.cancel();
        }
        pulses.clear();
        for (int i = 0; i < rings.length; i++) {
            if (rings[i] == null) { // There are no rings when the phone lies sideways.
                continue;
            }
            rings[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
            if (!on) {
                continue;
            }
            rings[i].setAlpha(0f);
            ObjectAnimator ring = ObjectAnimator.ofPropertyValuesHolder(rings[i],
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.25f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.25f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.35f, 0f));
            ring.setDuration(1800);
            ring.setStartDelay(i * 900L);
            ring.setRepeatCount(ValueAnimator.INFINITE);
            ring.start();
            pulses.add(ring);
        }
    }

    /** The last three sightings, under the buttons. Tapping one opens the bird's page. */
    private void showRecent(LinearLayout list) {
        new ViewModelProvider(this).get(SightingsViewModel.class).getSightings()
                .observe(getViewLifecycleOwner(), sightings -> {
                    list.removeAllViews();
                    if (sightings.isEmpty()) {
                        return;
                    }
                    LayoutInflater inflater = LayoutInflater.from(list.getContext());
                    TextView title = (TextView) inflater.inflate(R.layout.item_heading, list, false);
                    title.setText(R.string.recent);
                    list.addView(title);
                    Set<String> species = new HashSet<>();
                    for (SightingWithSpecies item : sightings) {
                        species.add(item.sighting.speciesCode);
                    }
                    TextView totals = (TextView) inflater.inflate(R.layout.item_recent, list, false);
                    totals.setText(getString(R.string.recent_line,
                            getResources().getQuantityString(R.plurals.species_count,
                                    species.size(), species.size()),
                            getResources().getQuantityString(R.plurals.sighting_count,
                                    sightings.size(), sightings.size())));
                    totals.setTextColor(MaterialColors.getColor(list,
                            com.google.android.material.R.attr.colorOnSurfaceVariant));
                    totals.setClickable(false);
                    totals.setBackground(null);
                    list.addView(totals);
                    for (SightingWithSpecies item : sightings.subList(0,
                            Math.min(3, sightings.size()))) {
                        TextView line =
                                (TextView) inflater.inflate(R.layout.item_recent, list, false);
                        String when = DateUtils.getRelativeTimeSpanString(item.sighting.timestamp,
                                System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
                        line.setText(getString(R.string.recent_line,
                                item.getBirdName(getString(R.string.language_code)), when));
                        line.setOnClickListener(view -> BirdInfoFragment.open(
                                NavHostFragment.findNavController(this),
                                item.sighting.speciesCode));
                        list.addView(line);
                    }
                });
    }

    private void startAlwaysListening() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            // Ask first. The user can turn the switch on again afterwards.
            View toggle = requireView().findViewById(R.id.always_listen);
            ((MaterialSwitch) toggle).setChecked(false);
            microphoneQuestion.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            notificationQuestion.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        viewModel.cancelListening();
        ListeningService.start(requireContext());
        message(R.string.always_listen_started).show();
    }

    private void listen() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            hideMicrophoneMessage();
            viewModel.startListening();
        } else {
            microphoneQuestion.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    /** After two refusals Android stops asking, and only the phone's settings can change it. */
    private void explainMicrophone() {
        microphoneMessage = message(R.string.microphone_needed);
        // It stays until the user taps the button or leaves, so there is time to read it.
        microphoneMessage.setDuration(Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.open_settings, button -> startActivity(
                        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", requireContext().getPackageName(), null))))
                .show();
    }

    private void hideMicrophoneMessage() {
        if (microphoneMessage != null) {
            microphoneMessage.dismiss();
            microphoneMessage = null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (Animator animator : pulses) {
            animator.cancel();
        }
        pulses.clear();
        hideMicrophoneMessage();
    }

    /** A message at the bottom of the screen, just above the tabs. */
    private Snackbar message(int text) {
        return Snackbar.make(requireView(), text, Snackbar.LENGTH_LONG)
                .setAnchorView(requireActivity().findViewById(R.id.bottom_bar));
    }

    @Override
    public void onStart() {
        super.onStart();
        viewModel.findLocation();
        game.refresh();
    }

    /** The app never records while its screen is hidden. Turning the phone does not count. */
    @Override
    public void onStop() {
        super.onStop();
        if (!requireActivity().isChangingConfigurations()) {
            viewModel.cancelListening();
        }
    }
}
