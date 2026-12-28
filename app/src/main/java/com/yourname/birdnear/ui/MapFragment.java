package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.maps.android.clustering.ClusterItem;
import com.google.maps.android.clustering.ClusterManager;
import com.yourname.birdnear.BuildConfig;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.databinding.FragmentMapBinding;

import java.util.ArrayList;
import java.util.List;

/** The second tab: a Google map with a marker for every sighting that has a place. */
public class MapFragment extends Fragment {

    public MapFragment() {
        super(R.layout.fragment_map);
    }

    /** One marker. */
    private static class Pin implements ClusterItem {
        final LatLng position;
        final String name;
        final String when;
        /** What a tap on the marker's label does. */
        final Runnable open;

        Pin(LatLng position, String name, String when, Runnable open) {
            this.position = position;
            this.name = name;
            this.when = when;
            this.open = open;
        }

        @NonNull
        @Override
        public LatLng getPosition() {
            return position;
        }

        @Override
        public String getTitle() {
            return name;
        }

        @Override
        public String getSnippet() {
            return when;
        }

        @Override
        public Float getZIndex() {
            return 0f;
        }
    }

    private static final long DAY = 24L * 60 * 60 * 1000;

    private final ClipPlayer player = new ClipPlayer();

    private FragmentMapBinding binding;
    private ClusterManager<Pin> clusters;
    private GoogleMap map;
    private List<SightingWithSpecies> own = List.of();
    private List<SharedSighting> everyone = List.of();

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentMapBinding.bind(view);
        int problem = !BuildConfig.HAS_MAPS_KEY ? R.string.map_no_key
                : GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(
                        requireContext()) != ConnectionResult.SUCCESS
                        ? R.string.map_unavailable : 0;
        if (problem != 0) {
            binding.message.setText(problem);
            binding.filters.setVisibility(View.GONE);
            return;
        }
        binding.emptyState.setVisibility(View.GONE);
        binding.sources.setOnCheckedStateChangeListener((group, checked) -> update(true));
        binding.times.setOnCheckedStateChangeListener((group, checked) -> update(true));

        SupportMapFragment child = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.map_container);
        if (child == null) {
            child = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.map_container, child).commit();
        }
        child.getMapAsync(this::mapReady);
    }

    private void mapReady(GoogleMap ready) {
        if (getView() == null) {
            return; // The user already left the tab.
        }
        map = ready;
        clusters = new ClusterManager<>(requireContext(), map);
        map.setOnCameraIdleListener(clusters);
        map.setOnMarkerClickListener(clusters);
        map.setOnInfoWindowClickListener(clusters);
        clusters.setOnClusterItemInfoWindowClickListener(pin -> pin.open.run());

        new ViewModelProvider(this).get(SightingsViewModel.class).getSightings()
                .observe(getViewLifecycleOwner(), sightings -> {
                    own = sightings;
                    update(true);
                });
        new ViewModelProvider(this).get(SharedViewModel.class).getNewest()
                .observe(getViewLifecycleOwner(), sightings -> {
                    everyone = sightings;
                    update(false); // New posts must not move the map while the user looks at it.
                });
    }

    /** Draws the markers that match the chosen filters. */
    private void update(boolean moveMap) {
        if (map == null || binding == null) {
            return;
        }
        int time = binding.times.getCheckedChipId();
        long since = time == R.id.time_day ? System.currentTimeMillis() - DAY
                : time == R.id.time_week ? System.currentTimeMillis() - 7 * DAY
                : time == R.id.time_month ? System.currentTimeMillis() - 30 * DAY : 0;
        int source = binding.sources.getCheckedChipId();

        clusters.clearItems();
        LatLngBounds.Builder bounds = LatLngBounds.builder();
        boolean any = false;
        for (Pin pin : source == R.id.source_mine ? ownPins(since)
                : sharedPins(since, source == R.id.source_nearby)) {
            clusters.addItem(pin);
            bounds.include(pin.position);
            any = true;
        }
        clusters.cluster();
        if (any && moveMap) {
            LatLngBounds area = bounds.build();
            // Show all markers, but not closer than a few streets.
            map.setOnMapLoadedCallback(() -> {
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(area, 120));
                if (map.getCameraPosition().zoom > 15) {
                    map.moveCamera(CameraUpdateFactory.zoomTo(15));
                }
            });
        }
    }

    private List<Pin> ownPins(long since) {
        List<Pin> pins = new ArrayList<>();
        for (SightingWithSpecies item : own) {
            if (item.sighting.lat == null || item.sighting.lng == null
                    || item.sighting.timestamp < since) {
                continue;
            }
            pins.add(new Pin(new LatLng(item.sighting.lat, item.sighting.lng),
                    item.getBirdName(getString(R.string.language_code)), when(item.sighting.timestamp),
                    () -> BirdInfoFragment.open(NavHostFragment.findNavController(this),
                            item.sighting.speciesCode)));
        }
        return pins;
    }

    private List<Pin> sharedPins(long since, boolean nearOnly) {
        AppPreferences preferences = new AppPreferences(requireContext());
        double[] place = preferences.getLastPlace();
        List<Pin> pins = new ArrayList<>();
        if (nearOnly && place == null) {
            return pins;
        }
        for (SharedSighting sighting : SharedFilter.apply(everyone, preferences.getBlockedUsers(),
                since, nearOnly ? place : null, preferences.getAlertRadiusKm(), "")) {
            if (sighting.lat != null) {
                pins.add(new Pin(new LatLng(sighting.lat, sighting.lng),
                        sighting.name(getString(R.string.language_code)), when(sighting.timestamp),
                        () -> SightingDetails.show(this, sighting, player, () -> update(false))));
            }
        }
        return pins;
    }

    private String when(long time) {
        return DateUtils.formatDateTime(requireContext(), time,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME);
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
        map = null;
    }
}
