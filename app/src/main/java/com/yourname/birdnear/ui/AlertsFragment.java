package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseUser;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.databinding.FragmentAlertsBinding;

import java.util.List;

/**
 * The Alerts tab: the birds that other users shared, newest first. A new one appears by itself, also
 * when the notifications are off. The user's own sightings are not here.
 */
public class AlertsFragment extends Fragment {

    private final ClipPlayer player = new ClipPlayer();

    private FragmentAlertsBinding binding;
    private SharedAdapter adapter;
    private List<SharedSighting> everyone = List.of();
    private boolean online = true;

    public AlertsFragment() {
        super(R.layout.fragment_alerts);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentAlertsBinding.bind(view);
        adapter = new SharedAdapter(sighting ->
                SightingDetails.show(this, sighting, player, this::update));
        binding.alertsList.setAdapter(adapter);
        binding.area.setOnCheckedStateChangeListener((group, checked) -> update());
        new ViewModelProvider(this).get(SharedViewModel.class).getNewest()
                .observe(getViewLifecycleOwner(), sightings -> {
                    everyone = sightings;
                    update();
                });
        Internet.watch(requireContext()).observe(getViewLifecycleOwner(), on -> {
            online = on;
            update();
        });
    }

    /** Also runs when the user comes back from the settings, where the distance may have changed. */
    @Override
    public void onResume() {
        super.onResume();
        update();
    }

    private void update() {
        if (binding == null) {
            return;
        }
        AppPreferences preferences = new AppPreferences(requireContext());
        int radiusKm = preferences.getAlertRadiusKm();
        binding.areaNearby.setText(getString(R.string.alert_radius, radiusKm));

        double[] place = preferences.getLastPlace();
        boolean nearOnly = binding.areaNearby.isChecked();
        FirebaseUser user = Account.user();
        List<SharedSighting> alerts = nearOnly && place == null ? List.of()
                : SharedFilter.fromOthers(everyone, user == null ? null : user.getUid(),
                        preferences.getReportedPosts(), preferences.getBlockedUsers(),
                        nearOnly ? place : null, radiusKm);
        adapter.setSightings(alerts, place);

        binding.emptyState.setVisibility(alerts.isEmpty() ? View.VISIBLE : View.GONE);
        binding.emptyText.setText(!Cloud.isConfigured() ? R.string.online_not_set_up
                : !online ? R.string.no_internet
                : nearOnly && place == null ? R.string.need_place : R.string.others_empty_text);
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
