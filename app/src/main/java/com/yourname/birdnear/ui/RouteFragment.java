package com.yourname.birdnear.ui;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.Dash;
import com.google.android.gms.maps.model.Gap;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MapColorScheme;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.yourname.birdnear.BuildConfig;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.BirdFacts;
import com.yourname.birdnear.databinding.FragmentRouteBinding;

import java.time.LocalDate;
import java.util.List;

/** A map with the usual yearly route of one kind of bird: a dashed line, its two ends, and now. */
public class RouteFragment extends Fragment {

    private static final String SPECIES_CODE = "speciesCode";

    public RouteFragment() {
        super(R.layout.fragment_route);
    }

    static void open(NavController navController, String speciesCode) {
        Bundle arguments = new Bundle();
        arguments.putString(SPECIES_CODE, speciesCode);
        navController.navigate(R.id.route, arguments);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentRouteBinding binding = FragmentRouteBinding.bind(view);
        BirdInfoViewModel viewModel = new ViewModelProvider(this).get(BirdInfoViewModel.class);
        viewModel.getFacts().observe(getViewLifecycleOwner(), facts -> {
            binding.routeText.setText(
                    RouteText.route(getResources(), facts, LocalDate.now().getMonthValue()));
            showMap(binding, facts);
        });
        viewModel.loadFacts(requireArguments().getString(SPECIES_CODE, ""));
    }

    private void showMap(FragmentRouteBinding binding, BirdFacts facts) {
        boolean possible = BuildConfig.HAS_MAPS_KEY && GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(requireContext()) == ConnectionResult.SUCCESS;
        if (!possible || facts.route().isEmpty()) {
            return; // The words above the map say the same.
        }
        if (!Internet.isOn(requireContext())) {
            Snackbar.make(binding.getRoot(), R.string.map_no_internet, Snackbar.LENGTH_LONG).show();
        }
        SupportMapFragment child = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.route_map);
        if (child == null) {
            child = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction().replace(R.id.route_map, child).commit();
        }
        child.getMapAsync(map -> {
            if (getView() != null) {
                draw(binding, map, facts);
            }
        });
    }

    private void draw(FragmentRouteBinding binding, GoogleMap map, BirdFacts facts) {
        map.clear();
        map.setMapColorScheme(MapColorScheme.FOLLOW_SYSTEM);
        map.getUiSettings().setMapToolbarEnabled(false);
        PolylineOptions line = new PolylineOptions().width(10)
                .color(MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorPrimary))
                .pattern(List.of(new Dash(30), new Gap(20)));
        LatLngBounds.Builder bounds = LatLngBounds.builder();
        BirdFacts.Stop first = null;
        for (BirdFacts.Stop stop : facts.route()) {
            if (stop != null) {
                first = first == null ? stop : first;
                line.add(position(stop));
                bounds.include(position(stop));
            }
        }
        map.addPolyline(line.add(position(first))); // Back to January: the year is a circle.
        BirdFacts.Stop now = facts.in(LocalDate.now().getMonthValue());
        for (BirdFacts.Stop stop : new BirdFacts.Stop[] {facts.north(), facts.south(), now}) {
            if (stop != null) {
                map.addMarker(new MarkerOptions().position(position(stop))
                        .title(RouteText.monthName(getResources(), stop.month()))
                        .snippet(RouteText.region(getResources(), stop))
                        .zIndex(stop == now ? 1 : 0)
                        .icon(BitmapDescriptorFactory.defaultMarker(stop == now
                                ? BitmapDescriptorFactory.HUE_ORANGE
                                : BitmapDescriptorFactory.HUE_AZURE)));
            }
        }
        // After the layout, so the map knows its size.
        binding.routeMap.post(() -> {
            try {
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 120));
            } catch (IllegalStateException e) { // The map is too small for that.
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(bounds.build().getCenter(), 2));
            }
        });
    }

    private static LatLng position(BirdFacts.Stop stop) {
        return new LatLng(stop.lat(), stop.lng());
    }
}
