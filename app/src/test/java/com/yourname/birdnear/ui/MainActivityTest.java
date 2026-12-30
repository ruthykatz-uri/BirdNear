package com.yourname.birdnear.ui;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import androidx.appcompat.widget.Toolbar;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
public class MainActivityTest {

    @Before
    public void finishWelcomeScreens() {
        new AppPreferences(ApplicationProvider.getApplicationContext()).setOnboardingDone();
    }

    @Test
    public void everyTabShowsItsOwnTitle() {
        assertEquals("Detect", titleOfTab(R.id.tab_detect));
        assertEquals("Map", titleOfTab(R.id.tab_map));
        assertEquals("Alerts", titleOfTab(R.id.tab_alerts));
        assertEquals("Sightings", titleOfTab(R.id.tab_sightings));
        assertEquals("Life list", titleOfTab(R.id.tab_life_list));
    }

    @Test
    @Config(qualifiers = "iw")
    public void tabsAreInHebrewOnAHebrewPhone() {
        assertEquals("זיהוי", titleOfTab(R.id.tab_detect));
        assertEquals("התראות", titleOfTab(R.id.tab_alerts));
        assertEquals("תצפיות", titleOfTab(R.id.tab_sightings));
    }

    private static String titleOfTab(int tabId) {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.<BottomNavigationView>findViewById(R.id.bottom_bar).setSelectedItemId(tabId);
        shadowOf(Looper.getMainLooper()).idle();
        return activity.<Toolbar>findViewById(R.id.toolbar).getTitle().toString();
    }
}
