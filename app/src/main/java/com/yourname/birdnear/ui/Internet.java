package com.yourname.birdnear.ui;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/** Whether the phone is connected to a network that leads to the internet. */
final class Internet {

    private Internet() {
    }

    static boolean isOn(Context context) {
        ConnectivityManager networks = context.getSystemService(ConnectivityManager.class);
        NetworkCapabilities now = networks.getNetworkCapabilities(networks.getActiveNetwork());
        return isOn(now);
    }

    private static boolean isOn(NetworkCapabilities network) {
        return network != null
                && network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /** The same, and again whenever it changes. */
    static LiveData<Boolean> watch(Context context) {
        Context app = context.getApplicationContext();
        ConnectivityManager networks = app.getSystemService(ConnectivityManager.class);
        return new LiveData<>() {
            private final ConnectivityManager.NetworkCallback callback =
                    new ConnectivityManager.NetworkCallback() {
                        @Override
                        public void onCapabilitiesChanged(@NonNull Network network,
                                @NonNull NetworkCapabilities now) {
                            tell(isOn(now)); // Also runs when only the signal gets better or worse.
                        }

                        @Override
                        public void onLost(@NonNull Network network) {
                            tell(false);
                        }
                    };

            private void tell(boolean on) {
                if (getValue() == null || getValue() != on) {
                    setValue(on);
                }
            }

            @Override
            protected void onActive() {
                tell(isOn(app));
                networks.registerDefaultNetworkCallback(callback,
                        new Handler(Looper.getMainLooper()));
            }

            @Override
            protected void onInactive() {
                networks.unregisterNetworkCallback(callback);
            }
        };
    }
}
