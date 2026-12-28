package com.yourname.birdnear.data;

import android.content.Context;
import android.content.SharedPreferences;

/** Small settings that are remembered between runs of the app. */
public class AppPreferences {

    private static final String FILE_NAME = "birdnear_settings";
    private static final String ONBOARDING_DONE = "onboarding_done";

    private final SharedPreferences preferences;

    public AppPreferences(Context context) {
        preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    /** True once the user has gone through the welcome screens. */
    public boolean isOnboardingDone() {
        return preferences.getBoolean(ONBOARDING_DONE, false);
    }

    public void setOnboardingDone() {
        preferences.edit().putBoolean(ONBOARDING_DONE, true).apply();
    }
}
