package com.yourname.birdnear.data;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.yourname.birdnear.background.NearbyCheckWorker;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Asks Google Play services, a part of most Android phones, where the phone is. */
public class LocationFinder {

    private static final double FAR_KM = 3;

    private final Context context;

    public LocationFinder(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Finds the phone's place once and hands it to {@code whenFound}. If the user did not allow
     * location, or the phone can't find it, nothing happens and the app works without a place.
     */
    public void find(Consumer<Location> whenFound) {
        // Allowing the precise place also allows the approximate one, so one check covers both.
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        CurrentLocationRequest request = new CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(TimeUnit.MINUTES.toMillis(5))
                .setDurationMillis(TimeUnit.SECONDS.toMillis(30))
                .build();
        LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(request, null)
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        AppPreferences preferences = new AppPreferences(context);
                        double[] before = preferences.getLastPlace();
                        preferences.setLastPlace(location.getLatitude(), location.getLongitude());
                        if (preferences.areAlertsOn() && isFar(before, location)) {
                            // Other birds are near now, also ones that were shared hours ago.
                            NearbyCheckWorker.checkNow(context, true);
                        }
                        whenFound.accept(location);
                    }
                });
    }

    private static boolean isFar(@Nullable double[] before, Location now) {
        return before == null || Distance.km(before[0], before[1], now.getLatitude(),
                now.getLongitude()) > FAR_KM;
    }
}
