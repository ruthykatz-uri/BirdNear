package com.yourname.birdnear.data;

import static org.junit.Assert.assertFalse;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class AppPreferencesTest {

    /** Versions up to 1.5 kept the switch under this name, from before there were terms of use. */
    @Test
    public void sharingFromBeforeTheTermsStaysOffUntilTheUserAgrees() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("birdnear_settings", Context.MODE_PRIVATE).edit()
                .putBoolean("share_sightings", true).commit();

        assertFalse(new AppPreferences(context).isSharing());
    }
}
