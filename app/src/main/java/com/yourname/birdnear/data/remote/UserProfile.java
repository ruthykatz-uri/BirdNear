package com.yourname.birdnear.data.remote;

import android.content.Context;
import android.util.Log;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.yourname.birdnear.data.AppPreferences;

import java.util.HashMap;
import java.util.Map;

/**
 * The user's private document on the server. It holds what the server needs to send alerts: whether
 * they are wanted, how far, to which phone, and about which place.
 */
public final class UserProfile {

    private UserProfile() {
    }

    public static void publish(Context context) {
        if (!Cloud.isConfigured()) {
            return;
        }
        AppPreferences preferences = new AppPreferences(context);
        boolean alerts = preferences.areAlertsOn();
        Account.ensureSignedIn().addOnSuccessListener(ignored -> {
            Map<String, Object> profile = new HashMap<>();
            profile.put("alertsOn", alerts);
            profile.put("alertRadiusKm", preferences.getAlertRadiusKm());
            double[] place = preferences.getLastPlace();
            if (alerts && place != null) {
                // Rounded to about a kilometre. The server needs no more than that.
                double lat = Math.round(place[0] * 100) / 100.0;
                double lng = Math.round(place[1] * 100) / 100.0;
                profile.put("lat", lat);
                profile.put("lng", lng);
                profile.put("geohash",
                        GeoFireUtils.getGeoHashForLocation(new GeoLocation(lat, lng)));
            }
            if (!alerts) {
                // Without alerts the server has no use for the place and the address.
                for (String field : new String[] {"lat", "lng", "geohash", "fcmToken"}) {
                    profile.put(field, FieldValue.delete());
                }
                write(profile);
                return;
            }
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(token -> {
                if (token.isSuccessful()) {
                    profile.put("fcmToken", token.getResult());
                }
                write(profile);
            });
        });
    }

    private static void write(Map<String, Object> profile) {
        FirebaseFirestore.getInstance().collection("users").document(Account.user().getUid())
                .set(profile, SetOptions.merge())
                .addOnFailureListener(e -> Log.w("UserProfile", "Could not save the profile", e));
    }
}
