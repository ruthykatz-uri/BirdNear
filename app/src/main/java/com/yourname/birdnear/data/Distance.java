package com.yourname.birdnear.data;

import android.location.Location;

/** How far two places are from each other. */
public final class Distance {

    private Distance() {
    }

    public static float km(double lat1, double lng1, double lat2, double lng2) {
        float[] metres = new float[1];
        Location.distanceBetween(lat1, lng1, lat2, lng2, metres);
        return metres[0] / 1000;
    }
}
