package com.yourname.birdnear.ui;

import java.util.Set;
import com.yourname.birdnear.data.local.AlertBird;
import com.yourname.birdnear.data.LocationFinder;
import com.yourname.birdnear.data.LastSpotted;
import com.google.maps.android.clustering.view.DefaultClusterRenderer;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.MapColorScheme;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.content.ContextCompat;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.ActivityResultLauncher;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.annotation.SuppressLint;
import android.Manifest;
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

/**
 * The second tab: a Google map with the birds of "My alerts" where they were last seen, the user's
 * own and shared sightings, and a blue dot where the user is.
 */
public class MapFragment extends Fragment {

    public MapFragment() {
        super(R.layout.fragment_map);
    }

    /** One marker. */
    private static class Pin implements ClusterItem {
        final LatLng position;
        final String name;
        final String when;
        /** The bird of an alert, or null for an ordinary sighting. */
        String alertCode;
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
    private DefaultClusterRenderer<Pin> renderer;
    private AlertCardAdapter cards;
    private final List<Pin> shown = new ArrayList<>();
    private List<AlertBird> alerts = List.of();
    /** Where the user is, as {lat, lng}, or null. */
    private double[] here;
    /** False until the map was moved to something worth looking at. */
    private boolean cameraPlaced;
    /** The permission question is asked by itself only once while the app runs. */
    private static boolean askedForLocation;

    private final ActivityResultLauncher<String[]> locationQuestion = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), answers -> showMyLocation(true));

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
            binding.bottomPanel.setVisibility(View.GONE);
            return;
        }
        binding.emptyState.setVisibility(View.GONE);
        cameraPlaced = false;
        if (!Internet.isOn(requireContext())) {
            Snackbar.make(view, R.string.map_no_internet, Snackbar.LENGTH_LONG).show();
        }
        cards = new AlertCardAdapter(new AlertCardAdapter.Actions() {
            @Override
            public void show(LastSpotted.Spot spot) {
                focus(spot);
            }

            @Override
            public void directions(LastSpotted.Spot spot) {
                openDirections(spot);
            }

            @Override
            public void about(LastSpotted.Spot spot) {
                BirdInfoFragment.open(NavHostFragment.findNavController(MapFragment.this),
                        spot.bird.speciesCode);
            }
        });
        binding.alertCards.setAdapter(cards);
        binding.locateButton.setOnClickListener(button -> {
            if (hasLocationPermission()) {
                showMyLocation(true);
            } else {
                askForLocation();
            }
        });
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
        map.setMapColorScheme(MapColorScheme.FOLLOW_SYSTEM);
        // The app has its own button, which stays above the cards.
        map.getUiSettings().setMyLocationButtonEnabled(false);
        map.getUiSettings().setMapToolbarEnabled(false);
        clusters = new ClusterManager<>(requireContext(), map);
        renderer = new DefaultClusterRenderer<Pin>(requireContext(), map, clusters) {
            @Override
            protected void onBeforeClusterItemRendered(@NonNull Pin pin,
                    @NonNull MarkerOptions options) {
                super.onBeforeClusterItemRendered(pin, options);
                if (pin.alertCode != null) {
                    options.icon(BitmapDescriptorFactory.defaultMarker(
                            BitmapDescriptorFactory.HUE_ORANGE));
                }
            }
        };
        clusters.setRenderer(renderer);
        map.setOnCameraIdleListener(clusters);
        map.setOnMarkerClickListener(clusters);
        map.setOnInfoWindowClickListener(clusters);
        clusters.setOnClusterItemInfoWindowClickListener(pin -> pin.open.run());

        // Keeps Google's logo and the map's centre clear of the chips and the cards.
        View.OnLayoutChangeListener padding = (v, l, t, r, b, ol, ot, or, ob) -> padMap();
        binding.filters.addOnLayoutChangeListener(padding);
        binding.bottomPanel.addOnLayoutChangeListener(padding);
        padMap();

        here = new AppPreferences(requireContext()).getLastPlace();
        if (hasLocationPermission()) {
            showMyLocation(false);
        } else if (!askedForLocation) {
            askedForLocation = true;
            askForLocation();
        }

        new ViewModelProvider(this).get(AlertsViewModel.class).getBirds()
                .observe(getViewLifecycleOwner(), birds -> {
                    alerts = birds;
                    update(false);
                });
        new ViewModelProvider(this).get(SightingsViewModel.class).getSightings()
                .observe(getViewLifecycleOwner(), sightings -> {
                    own = sightings;
                    update(false);
                });
        new ViewModelProvider(this).get(SharedViewModel.class).getNewest()
                .observe(getViewLifecycleOwner(), sightings -> {
                    everyone = sightings;
                    update(false); // New posts must not move the map while the user looks at it.
                });
    }

    private void padMap() {
        if (map != null && binding != null) {
            // On a phone that lies sideways the cards would leave no map at all.
            int top = binding.filters.getHeight();
            int most = Math.max(0, binding.mapContainer.getHeight() / 2 - top);
            map.setPadding(0, top, 0, Math.min(most, binding.bottomPanel.getHeight()));
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void askForLocation() {
        locationQuestion.launch(new String[] {Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    /**
     * Turns on the blue dot, which Google Maps keeps moving by itself, and finds the user's place.
     *
     * @param goThere true to move the map to the user
     */
    @SuppressLint("MissingPermission") // Checked in the first line.
    private void showMyLocation(boolean goThere) {
        if (map == null || binding == null || !hasLocationPermission()) {
            return;
        }
        map.setMyLocationEnabled(true);
        new LocationFinder(requireContext()).find(location -> {
            if (map == null || binding == null) {
                return;
            }
            here = new double[] {location.getLatitude(), location.getLongitude()};
            if (goThere || !cameraPlaced && shown.isEmpty()) {
                cameraPlaced = true;
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(here[0], here[1]), 15));
                update(false);
            } else {
                update(!cameraPlaced);
            }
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
        boolean myAlerts = source == R.id.source_alerts;
        // "My alerts" always shows the last place of each bird, however old.
        binding.timesRow.setVisibility(myAlerts ? View.GONE : View.VISIBLE);

        List<LastSpotted.Spot> spots = myAlerts ? alertSpots() : List.of();
        cards.show(spots, here);
        binding.alertCards.setVisibility(spots.isEmpty() ? View.GONE : View.VISIBLE);
        binding.alertsHint.setVisibility(myAlerts && spots.isEmpty() ? View.VISIBLE : View.GONE);

        shown.clear();
        if (myAlerts) {
            for (LastSpotted.Spot spot : spots) {
                if (spot.lat != null) {
                    Pin pin = new Pin(new LatLng(spot.lat, spot.lng),
                            spot.bird.getName(getString(R.string.language_code)),
                            spot.seenAt == 0 ? "" : when(spot.seenAt),
                            () -> BirdInfoFragment.open(NavHostFragment.findNavController(this),
                                    spot.bird.speciesCode));
                    pin.alertCode = spot.bird.speciesCode;
                    shown.add(pin);
                }
            }
        } else {
            shown.addAll(source == R.id.source_mine ? ownPins(since)
                    : sharedPins(since, source == R.id.source_nearby));
        }
        clusters.clearItems();
        clusters.addItems(shown);
        clusters.cluster();

        if (!shown.isEmpty() && (moveMap || !cameraPlaced)) {
            cameraPlaced = true;
            LatLngBounds.Builder bounds = LatLngBounds.builder();
            for (Pin pin : shown) {
                bounds.include(pin.position);
            }
            if (myAlerts && here != null) {
                bounds.include(new LatLng(here[0], here[1]));
            }
            LatLngBounds area = bounds.build();
            // After the layout, so the map knows its size.
            binding.mapContainer.post(() -> fit(area));
        }
    }

    /** Shows the whole area, but not closer than a few streets. */
    private void fit(LatLngBounds area) {
        if (map == null) {
            return;
        }
        if (area.northeast.equals(area.southwest)) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(area.northeast, 15));
            return;
        }
        try {
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(area, 80));
        } catch (IllegalStateException e) { // The map is too small for that.
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(area.getCenter(), 10));
        }
        if (map.getCameraPosition().zoom > 15) {
            map.moveCamera(CameraUpdateFactory.zoomTo(15));
        }
    }

    private List<LastSpotted.Spot> alertSpots() {
        AppPreferences preferences = new AppPreferences(requireContext());
        Set<String> blocked = preferences.getBlockedUsers();
        List<SharedSighting> others = new ArrayList<>();
        for (SharedSighting sighting : SharedFilter.withoutReported(everyone,
                preferences.getReportedPosts())) {
            if (!sighting.hidden && !blocked.contains(sighting.userId)) {
                others.add(sighting);
            }
        }
        return LastSpotted.find(alerts, own, others);
    }

    /** Moves the map to the bird of a card, and opens the label of its marker. */
    private void focus(LastSpotted.Spot spot) {
        if (map == null || spot.lat == null) {
            return;
        }
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(spot.lat, spot.lng), 16),
                new GoogleMap.CancelableCallback() {
                    @Override
                    public void onFinish() {
                        if (binding != null) {
                            // The markers are drawn a moment after the map stops.
                            binding.getRoot().postDelayed(() -> openLabel(spot.bird.speciesCode), 400);
                        }
                    }

                    @Override
                    public void onCancel() {
                    }
                });
    }

    private void openLabel(String speciesCode) {
        if (renderer == null) {
            return; // The user left the tab meanwhile.
        }
        for (Pin pin : shown) {
            if (speciesCode.equals(pin.alertCode) && renderer.getMarker(pin) != null) {
                renderer.getMarker(pin).showInfoWindow();
            }
        }
    }

    /** Hands the place to the phone's map app, or to the browser if it has none. */
    private void openDirections(LastSpotted.Spot spot) {
        String place = spot.lat + "," + spot.lng;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + place + "("
                    + Uri.encode(spot.bird.getName(getString(R.string.language_code))) + ")")));
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=" + place)));
            } catch (ActivityNotFoundException none) {
                Snackbar.make(requireView(), R.string.action_failed, Snackbar.LENGTH_LONG).show();
            }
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
        for (SharedSighting sighting : SharedFilter.apply(SharedFilter.withoutReported(everyone,
                preferences.getReportedPosts()), preferences.getBlockedUsers(),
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
        renderer = null;
    }
}
