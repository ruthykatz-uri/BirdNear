package com.yourname.birdnear.ui;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import com.yourname.birdnear.data.local.AlertBird;
import com.yourname.birdnear.data.LocationFinder;
import com.yourname.birdnear.data.LastSpotted;
import com.google.maps.android.clustering.view.DefaultClusterRenderer;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polygon;
import com.google.android.gms.maps.model.PolygonOptions;
import com.google.firebase.auth.FirebaseUser;
import com.google.android.gms.maps.model.MapColorScheme;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.ActivityResultLauncher;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.annotation.SuppressLint;
import android.Manifest;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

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
import com.yourname.birdnear.data.Distance;
import com.yourname.birdnear.data.game.Explore;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.databinding.FragmentMapBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * The second tab: a Google map with the game's birds and places, the birds of "My alerts" where they
 * were last seen, the user's own and shared sightings, and a blue dot where the user is.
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
        /** The bird of a card, or null for an ordinary sighting. */
        String cardCode;
        float colour = BitmapDescriptorFactory.HUE_ORANGE;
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
    /** Wide enough to show where a walk could go. */
    private static final int WALK_ZOOM = 14;
    /** So far the user must have moved to take the game's map along. */
    private static final double MOVED_KM = 1;

    private final ClipPlayer player = new ClipPlayer();

    private FragmentMapBinding binding;
    private ClusterManager<Pin> clusters;
    private GoogleMap map;
    private DefaultClusterRenderer<Pin> renderer;
    private AlertCardAdapter cards;
    private ExploreCardAdapter exploreCards;
    /** The squares where the user found birds. */
    private final Map<Game.Place, Polygon> squares = new HashMap<>();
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
    private boolean online = true;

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
        if (isSideways()) {
            placeCardsBeside();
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
        exploreCards = new ExploreCardAdapter(this::focus, code -> BirdInfoFragment.open(
                NavHostFragment.findNavController(this), code));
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
                if (pin.cardCode != null) {
                    options.icon(BitmapDescriptorFactory.defaultMarker(pin.colour));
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
        // First how to walk safely, and then the question about the place.
        SafetyNotice.showOnce(requireContext(), () -> {
            if (binding == null) {
                return;
            }
            if (hasLocationPermission()) {
                showMyLocation(false);
            } else if (!askedForLocation) {
                askedForLocation = true;
                askForLocation();
            }
        });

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
        Internet.watch(requireContext()).observe(getViewLifecycleOwner(), on -> {
            online = on;
            update(false);
        });
    }

    private boolean isSideways() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    /** On a phone that lies sideways the cards stand beside the map; below it, they would hide it. */
    private void placeCardsBeside() {
        int width = getResources().getDimensionPixelSize(R.dimen.side_cards);
        FrameLayout.LayoutParams panel =
                (FrameLayout.LayoutParams) binding.bottomPanel.getLayoutParams();
        panel.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        panel.height = ViewGroup.LayoutParams.MATCH_PARENT;
        panel.gravity = Gravity.END;
        panel.topMargin = getResources().getDimensionPixelSize(R.dimen.chips_row);
        binding.bottomPanel.setOrientation(LinearLayout.HORIZONTAL);
        ((LinearLayout.LayoutParams) binding.locateButton.getLayoutParams()).gravity =
                Gravity.BOTTOM;
        for (View side : List.of(binding.alertsHint, binding.alertCards)) {
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) side.getLayoutParams();
            params.width = width;
            params.height = side == binding.alertCards ? ViewGroup.LayoutParams.MATCH_PARENT
                    : ViewGroup.LayoutParams.WRAP_CONTENT;
            params.bottomMargin = 0;
        }
        ((LinearLayoutManager) binding.alertCards.getLayoutManager())
                .setOrientation(RecyclerView.VERTICAL);
        LinearLayout.LayoutParams legend =
                (LinearLayout.LayoutParams) binding.legend.getLayoutParams();
        legend.setMarginStart(legend.leftMargin);
        legend.setMarginEnd(width);
    }

    private void padMap() {
        if (map != null && binding != null) {
            int top = binding.filters.getHeight();
            if (isSideways()) {
                int side = binding.alertCards.getVisibility() == View.VISIBLE
                        || binding.alertsHint.getVisibility() == View.VISIBLE
                        ? getResources().getDimensionPixelSize(R.dimen.side_cards) : 0;
                boolean cardsLeft =
                        binding.bottomPanel.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                map.setPadding(cardsLeft ? side : 0, top, cardsLeft ? 0 : side, 0);
                return;
            }
            // In a small window the cards would leave no map at all.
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
            double[] before = here;
            here = new double[] {location.getLatitude(), location.getLongitude()};
            boolean moved = before == null
                    || Distance.km(before[0], before[1], here[0], here[1]) > MOVED_KM;
            if (goThere || !cameraPlaced && shown.isEmpty() || isExploring() && moved) {
                cameraPlaced = true;
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(here[0], here[1]), isExploring() ? WALK_ZOOM : 15));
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
        boolean exploring = isExploring();
        // "My alerts" always shows the last place of each bird, however old. The game has its own time.
        binding.timesRow.setVisibility(myAlerts || exploring ? View.GONE : View.VISIBLE);
        binding.legend.setVisibility(exploring ? View.VISIBLE : View.GONE);

        List<LastSpotted.Spot> spots = myAlerts ? alertSpots() : List.of();
        List<Explore.Nearby> nearby = exploring ? birdsNearby() : List.of();
        cards.show(spots, here);
        exploreCards.show(nearby);
        RecyclerView.Adapter<?> adapter = exploring ? exploreCards : cards;
        if (binding.alertCards.getAdapter() != adapter) {
            binding.alertCards.setAdapter(adapter);
        }
        boolean noCards = spots.isEmpty() && nearby.isEmpty();
        binding.alertCards.setVisibility(noCards ? View.GONE : View.VISIBLE);
        binding.alertsHint.setVisibility(
                (myAlerts || exploring) && noCards ? View.VISIBLE : View.GONE);
        binding.hint.setText(myAlerts ? R.string.alerts_empty
                : !online ? R.string.no_internet
                : here == null ? R.string.explore_need_place : R.string.explore_empty);
        drawSquares(exploring);

        shown.clear();
        if (exploring) {
            for (Explore.Nearby bird : nearby) {
                shown.add(pinOf(bird));
            }
        } else if (myAlerts) {
            for (LastSpotted.Spot spot : spots) {
                if (spot.lat != null) {
                    Pin pin = new Pin(new LatLng(spot.lat, spot.lng),
                            spot.bird.getName(getString(R.string.language_code)),
                            spot.seenAt == 0 ? "" : when(spot.seenAt),
                            () -> BirdInfoFragment.open(NavHostFragment.findNavController(this),
                                    spot.bird.speciesCode));
                    pin.cardCode = spot.bird.speciesCode;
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

        if (exploring && here != null) {
            if (moveMap || !cameraPlaced) {
                cameraPlaced = true;
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(here[0], here[1]), WALK_ZOOM));
            }
        } else if (!shown.isEmpty() && (moveMap || !cameraPlaced)) {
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

    private boolean isExploring() {
        return binding.sources.getCheckedChipId() == R.id.source_explore;
    }

    /** The birds of the game's map: shared by others, around the user, in the last days. */
    private List<Explore.Nearby> birdsNearby() {
        if (here == null) {
            return List.of();
        }
        AppPreferences preferences = new AppPreferences(requireContext());
        Set<String> mine = new HashSet<>();
        for (SightingWithSpecies item : own) {
            mine.add(item.sighting.speciesCode);
        }
        FirebaseUser user = Cloud.isConfigured() ? Account.user() : null;
        return Explore.find(SharedFilter.fromOthers(everyone, user == null ? null : user.getUid(),
                preferences.getReportedPosts(), preferences.getBlockedUsers(), here,
                preferences.getAlertRadiusKm()), mine, here, System.currentTimeMillis());
    }

    private Pin pinOf(Explore.Nearby bird) {
        SharedSighting sighting = bird.sighting();
        double[] place = Explore.pinPlace(sighting);
        Pin pin = new Pin(new LatLng(place[0], place[1]),
                sighting.name(getString(R.string.language_code)),
                getString(R.string.explore_area, when(sighting.timestamp)),
                () -> SightingDetails.show(this, sighting, player, () -> update(false)));
        pin.cardCode = sighting.speciesCode;
        pin.colour = bird.isNew() ? BitmapDescriptorFactory.HUE_ORANGE
                : BitmapDescriptorFactory.HUE_AZURE;
        return pin;
    }

    /**
     * Colours every square of about 1 km where the user has found a bird. A square is drawn once and
     * then only hidden: Google Maps leaves some on the screen when they are removed while it loads.
     */
    private void drawSquares(boolean visible) {
        Set<Game.Place> places = new HashSet<>();
        for (SightingWithSpecies item : own) {
            if (item.sighting.lat != null && item.sighting.lng != null) {
                places.add(Game.Place.of(item.sighting.lat, item.sighting.lng));
            }
        }
        squares.forEach((place, square) -> square.setVisible(visible && places.contains(place)));
        if (!visible) {
            return;
        }
        places.removeAll(squares.keySet());
        int colour = ContextCompat.getColor(requireContext(), R.color.explored);
        for (Game.Place place : places) {
            squares.put(place, map.addPolygon(new PolygonOptions()
                    .add(new LatLng(place.south(), place.west()),
                            new LatLng(place.north(), place.west()),
                            new LatLng(place.north(), place.east()),
                            new LatLng(place.south(), place.east()))
                    .strokeWidth(3).strokeColor(colour)
                    .fillColor(ColorUtils.setAlphaComponent(colour, 70))));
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

    private void focus(LastSpotted.Spot spot) {
        if (spot.lat != null) {
            focus(new LatLng(spot.lat, spot.lng), 16, spot.bird.speciesCode);
        }
    }

    /** Not closer than the walk: the place of a shared bird is only a rough one. */
    private void focus(Explore.Nearby bird) {
        double[] place = Explore.pinPlace(bird.sighting());
        focus(new LatLng(place[0], place[1]), WALK_ZOOM, bird.sighting().speciesCode);
    }

    /** Moves the map to the bird of a card, and opens the label of its marker. */
    private void focus(LatLng place, int zoom, String speciesCode) {
        if (map == null) {
            return;
        }
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(place, zoom),
                new GoogleMap.CancelableCallback() {
                    @Override
                    public void onFinish() {
                        if (binding != null) {
                            // The markers are drawn a moment after the map stops.
                            binding.getRoot().postDelayed(() -> openLabel(speciesCode), 400);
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
            if (speciesCode.equals(pin.cardCode) && renderer.getMarker(pin) != null) {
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
        squares.clear();
        renderer = null;
    }
}
