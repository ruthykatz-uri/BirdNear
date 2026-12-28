package com.yourname.birdnear.data;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Asks Google Play services, a part of most Android phones, where the phone is. */
public class LocationFinder {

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
                        new AppPreferences(context)
                                .setLastPlace(location.getLatitude(), location.getLongitude());
                        whenFound.accept(location);
                    }
                });
    }
}
