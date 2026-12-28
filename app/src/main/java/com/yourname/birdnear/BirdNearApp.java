package com.yourname.birdnear;

import android.app.Application;

import com.yourname.birdnear.background.Alerts;
import com.yourname.birdnear.data.remote.Cloud;

/** Android creates this object first, before any screen. */
public class BirdNearApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Cloud.start(this);
        Alerts.createChannels(this);
    }
}
