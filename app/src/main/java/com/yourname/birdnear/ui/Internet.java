package com.yourname.birdnear.ui;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

/** Whether the phone is connected to a network that leads to the internet. */
final class Internet {

    private Internet() {
    }

    static boolean isOn(Context context) {
        ConnectivityManager networks = context.getSystemService(ConnectivityManager.class);
        NetworkCapabilities now = networks.getNetworkCapabilities(networks.getActiveNetwork());
        return now != null && now.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
