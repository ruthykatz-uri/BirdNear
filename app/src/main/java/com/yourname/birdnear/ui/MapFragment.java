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
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.databinding.FragmentMapBinding;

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
        final String speciesCode;

        Pin(LatLng position, String name, String when, String speciesCode) {
            this.position = position;
            this.name = name;
            this.when = when;
            this.speciesCode = speciesCode;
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

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentMapBinding binding = FragmentMapBinding.bind(view);
        int problem = !BuildConfig.HAS_MAPS_KEY ? R.string.map_no_key
                : GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(
                        requireContext()) != ConnectionResult.SUCCESS
                        ? R.string.map_unavailable : 0;
        if (problem != 0) {
            binding.message.setText(problem);
            return;
        }
        binding.emptyState.setVisibility(View.GONE);

        SupportMapFragment map = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.map_container);
        if (map == null) {
            map = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.map_container, map).commit();
        }
        map.getMapAsync(this::showSightings);
    }

    private void showSightings(GoogleMap map) {
        if (getView() == null) {
            return; // The user already left the tab.
        }
        ClusterManager<Pin> clusters = new ClusterManager<>(requireContext(), map);
        map.setOnCameraIdleListener(clusters);
        map.setOnMarkerClickListener(clusters);
        map.setOnInfoWindowClickListener(clusters);
        clusters.setOnClusterItemInfoWindowClickListener(pin -> BirdInfoFragment.open(
                NavHostFragment.findNavController(this), pin.speciesCode));

        new ViewModelProvider(this).get(SightingsViewModel.class).getSightings()
                .observe(getViewLifecycleOwner(), sightings -> {
                    clusters.clearItems();
                    LatLngBounds bounds = addPins(clusters, sightings);
                    clusters.cluster();
                    if (bounds != null) {
                        // Show all markers, but not closer than a few streets.
                        map.setOnMapLoadedCallback(() -> {
                            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 120));
                            if (map.getCameraPosition().zoom > 15) {
                                map.moveCamera(CameraUpdateFactory.zoomTo(15));
                            }
                        });
                    }
                });
    }

    /** Adds the markers, and returns the area they cover, or null if there are none. */
    @Nullable
    private LatLngBounds addPins(ClusterManager<Pin> clusters, List<SightingWithSpecies> sightings) {
        LatLngBounds.Builder bounds = LatLngBounds.builder();
        boolean any = false;
        for (SightingWithSpecies item : sightings) {
            if (item.sighting.lat == null || item.sighting.lng == null) {
                continue;
            }
            LatLng position = new LatLng(item.sighting.lat, item.sighting.lng);
            String when = DateUtils.formatDateTime(requireContext(), item.sighting.timestamp,
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME);
            clusters.addItem(new Pin(position,
                    item.getBirdName(getString(R.string.language_code)), when,
                    item.sighting.speciesCode));
            bounds.include(position);
            any = true;
        }
        return any ? bounds.build() : null;
    }
}
