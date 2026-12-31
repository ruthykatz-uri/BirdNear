package com.yourname.birdnear.ui;

import android.content.Context;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;

/** How to play without getting hurt and without disturbing birds. Shown once, before the first game. */
final class SafetyNotice {

    private SafetyNotice() {
    }

    /** @param read runs after "Got it", or at once if the user has read it before */
    static void showOnce(Context context, Runnable read) {
        AppPreferences preferences = new AppPreferences(context);
        if (preferences.wasSafetyShown()) {
            read.run();
            return;
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.safety_title)
                .setMessage(R.string.safety_text)
                .setPositiveButton(R.string.got_it, (dialog, which) -> {
                    preferences.setSafetyShown();
                    read.run();
                })
                .setCancelable(false)
                .show();
    }
}
