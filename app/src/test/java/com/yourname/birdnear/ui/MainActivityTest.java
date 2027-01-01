package com.yourname.birdnear.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Cloud;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;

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
        assertEquals("Game", titleOfTab(R.id.tab_game));
    }

    @Test
    @Config(qualifiers = "iw")
    public void tabsAreInHebrewOnAHebrewPhone() {
        assertEquals("זיהוי", titleOfTab(R.id.tab_detect));
        assertEquals("התראות", titleOfTab(R.id.tab_alerts));
        assertEquals("תצפיות", titleOfTab(R.id.tab_sightings));
        assertEquals("משחק", titleOfTab(R.id.tab_game));
    }

    /** People who updated the app did not see the welcome page about sharing. */
    @Test
    public void whoUpdatedIsAskedOnceBeforeAnythingIsShared() {
        AppPreferences preferences = new AppPreferences(ApplicationProvider.getApplicationContext());
        Robolectric.buildActivity(MainActivity.class).setup();
        assumeTrue(Cloud.isConfigured());
        AlertDialog notice = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(notice.isShowing());
        assertFalse(preferences.isSharing());

        notice.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(preferences.isSharing());

        ShadowDialog.reset();
        Robolectric.buildActivity(MainActivity.class).setup();
        assertNull(ShadowDialog.getLatestDialog());
    }

    /** A page that was open in a tab comes back with the tab, and the bottom bar must say so. */
    @Test
    public void theBottomBarMarksTheTabThatIsOpen() {
        int[] tabs = {R.id.tab_detect, R.id.tab_map, R.id.tab_alerts, R.id.tab_sightings, R.id.tab_game};
        for (int tab : tabs) {
            for (int other : tabs) {
                if (tab == other) {
                    continue;
                }
                MainActivity activity =
                        Robolectric.buildActivity(MainActivity.class).setup().visible().get();
                BottomNavigationView bar = activity.findViewById(R.id.bottom_bar);
                NavController pages = Navigation.findNavController(activity, R.id.tab_content);
                open(bar, tab);
                BirdInfoFragment.open(pages, "hoopoe");
                shadowOf(Looper.getMainLooper()).idle();
                assertPlace(pages, bar, R.id.bird_info, tab);
                open(bar, other);
                assertPlace(pages, bar, other, other);
                open(bar, tab);
                assertPlace(pages, bar, R.id.bird_info, tab);
                pages.navigateUp();
                shadowOf(Looper.getMainLooper()).idle();
                assertPlace(pages, bar, tab, tab);
            }
        }
    }

    /** Hebrew titles lost their first letters when the back arrow went away. */
    @Test
    @Config(qualifiers = "iw")
    public void theWholeTitleIsShownAfterAPageWithABackArrow() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        BottomNavigationView bar = activity.findViewById(R.id.bottom_bar);
        Toolbar toolbar = activity.findViewById(R.id.toolbar);
        open(bar, R.id.tab_game);
        Navigation.findNavController(activity, R.id.tab_content).navigate(R.id.settings);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        open(bar, R.id.tab_map);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));

        TextView title = titleView(toolbar);
        assertEquals("מפה", title.getText().toString());
        // Hebrew starts on the right, so the right end of the text has to be inside the view.
        float end = title.getLayout().getLineRight(0) - title.getScrollX();
        assertTrue("The title ends at " + end + " of " + title.getWidth(),
                end <= title.getWidth() + 1);
    }

    private static TextView titleView(Toolbar toolbar) {
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            if (toolbar.getChildAt(i) instanceof TextView text
                    && toolbar.getTitle().toString().contentEquals(text.getText())) {
                return text;
            }
        }
        throw new AssertionError("The bar has no title");
    }

    private static void open(BottomNavigationView bar, int tab) {
        bar.findViewById(tab).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void assertPlace(NavController pages, BottomNavigationView bar, int page, int tab) {
        assertEquals(name(bar, page), name(bar, pages.getCurrentDestination().getId()));
        assertEquals(name(bar, tab), name(bar, bar.getSelectedItemId()));
    }

    private static String name(View view, int id) {
        return view.getResources().getResourceEntryName(id);
    }

    private static String titleOfTab(int tabId) {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.<BottomNavigationView>findViewById(R.id.bottom_bar).setSelectedItemId(tabId);
        shadowOf(Looper.getMainLooper()).idle();
        return activity.<Toolbar>findViewById(R.id.toolbar).getTitle().toString();
    }
}
