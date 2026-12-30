package com.yourname.birdnear.ui;

import android.Manifest;
import android.os.Build;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.remote.Cloud;

import java.util.ArrayList;
import java.util.List;

/**
 * What one welcome page shows. A record is a short way to write a class that only holds values: Java
 * adds the constructor and the methods icon(), title() and so on by itself.
 *
 * @param permissions what to ask for on this page. Empty for a page that only explains.
 */
record OnboardingPage(
        @DrawableRes int icon,
        @StringRes int title,
        @StringRes int text,
        @StringRes int button,
        String... permissions) {

    boolean asksPermission() {
        return permissions.length > 0;
    }

    /** Its button is "I agree". From then on every saved bird is shared by itself. */
    boolean isAboutSharing() {
        return title == R.string.share_notice_title;
    }

    /** All the pages in order: three slides, sharing, then one page for each permission. */
    static List<OnboardingPage> createAll() {
        List<OnboardingPage> pages = new ArrayList<>();
        pages.add(new OnboardingPage(R.drawable.welcome_bird,
                R.string.welcome_sound_title, R.string.welcome_sound_text, R.string.next));
        pages.add(new OnboardingPage(R.drawable.ic_camera,
                R.string.welcome_photo_title, R.string.welcome_photo_text, R.string.next));
        pages.add(new OnboardingPage(R.drawable.ic_map,
                R.string.welcome_map_title, R.string.welcome_map_text, R.string.next));
        // Without a server there is nobody to share with.
        if (Cloud.isConfigured()) {
            pages.add(new OnboardingPage(R.drawable.ic_share,
                    R.string.share_notice_title, R.string.share_notice_text, R.string.rules_agree));
        }

        pages.add(new OnboardingPage(R.drawable.ic_mic,
                R.string.microphone_title, R.string.microphone_text, R.string.microphone_button,
                Manifest.permission.RECORD_AUDIO));
        pages.add(new OnboardingPage(R.drawable.ic_camera,
                R.string.camera_title, R.string.camera_text, R.string.camera_button,
                Manifest.permission.CAMERA));
        // Android wants both location permissions together. The user chooses exact or approximate.
        pages.add(new OnboardingPage(R.drawable.ic_location,
                R.string.location_title, R.string.location_text, R.string.location_button,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION));
        // Before Android 13 apps could send notifications without asking.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pages.add(new OnboardingPage(R.drawable.ic_notifications,
                    R.string.notifications_title, R.string.notifications_text,
                    R.string.notifications_button, Manifest.permission.POST_NOTIFICATIONS));
        }
        return pages;
    }
}
