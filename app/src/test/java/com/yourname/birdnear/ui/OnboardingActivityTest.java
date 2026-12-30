package com.yourname.birdnear.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Looper;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Cloud;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowChoreographer;

import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
public class OnboardingActivityTest {

    /** The page about sharing comes first, if this copy of the app has a server. */
    private static final int FIRST_QUESTION = 3;

    private final Application app = ApplicationProvider.getApplicationContext();

    @Test
    public void firstLaunchOpensTheWelcomeScreens() {
        Activity main = Robolectric.buildActivity(MainActivity.class).create().get();

        assertEquals(OnboardingActivity.class.getName(), nextScreen(main));
        assertTrue(main.isFinishing());
    }

    @Test
    public void refusingEverythingStillOpensTheApp() {
        Activity welcome = Robolectric.buildActivity(OnboardingActivity.class).setup().get();

        click(welcome, R.id.second_button); // Skip the slides
        assertEquals(FIRST_QUESTION, page(welcome));
        while (!welcome.isFinishing()) {
            click(welcome, R.id.second_button); // Not now
        }

        assertTrue(new AppPreferences(app).isOnboardingDone());
        assertFalse(new AppPreferences(app).isSharing());
        assertEquals(MainActivity.class.getName(), nextScreen(welcome));
    }

    /** The slide over three pages used to miss, and the page did not match its button. */
    @Test
    public void skippingOnASlowPhoneShowsTheRightPage() {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(500)); // Two pictures a second
        Activity welcome = Robolectric.buildActivity(OnboardingActivity.class).setup().get();

        click(welcome, R.id.second_button);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));

        assertEquals(FIRST_QUESTION, pageOnScreen(welcome));
    }

    @Test
    public void birdsAreSharedOnlyAfterAgreeing() {
        Cloud.start(app);
        assumeTrue(Cloud.isConfigured());
        Activity welcome = Robolectric.buildActivity(OnboardingActivity.class).setup().get();
        click(welcome, R.id.second_button);
        TextView button = welcome.findViewById(R.id.main_button);
        assertEquals(app.getString(R.string.rules_agree), button.getText().toString());
        assertFalse(new AppPreferences(app).isSharing());

        click(welcome, R.id.main_button);

        assertTrue(new AppPreferences(app).isSharing());
        assertEquals(FIRST_QUESTION + 1, page(welcome));
    }

    @Test
    public void allowingGoesToTheNextPage() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        Activity welcome = Robolectric.buildActivity(OnboardingActivity.class).setup().get();
        int microphone = skipToMicrophone(welcome);

        click(welcome, R.id.main_button);

        assertEquals(microphone + 1, page(welcome));
        assertFalse(new AppPreferences(app).isOnboardingDone());
    }

    @Test
    public void onlyAllowingNotificationsTurnsAlertsOn() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.POST_NOTIFICATIONS);
        Activity welcome = Robolectric.buildActivity(OnboardingActivity.class).setup().get();
        skipToMicrophone(welcome);

        click(welcome, R.id.main_button); // Microphone
        assertFalse(new AppPreferences(app).areAlertsOn());
        for (int i = 0; i < 10 && !welcome.isFinishing(); i++) {
            click(welcome, R.id.main_button);
        }

        assertTrue(new AppPreferences(app).areAlertsOn());
    }

    @Test
    public void turningThePhoneKeepsThePage() {
        ActivityController<OnboardingActivity> controller =
                Robolectric.buildActivity(OnboardingActivity.class).setup();
        int microphone = skipToMicrophone(controller.get());

        controller.recreate();

        assertEquals(microphone, page(controller.get()));
        TextView button = controller.get().findViewById(R.id.main_button);
        assertEquals(app.getString(R.string.microphone_button), button.getText().toString());
    }

    /** @return the number of the page about the microphone */
    private static int skipToMicrophone(Activity welcome) {
        click(welcome, R.id.second_button);
        if (Cloud.isConfigured()) {
            click(welcome, R.id.second_button); // Not sharing
        }
        return page(welcome);
    }

    private static void click(Activity activity, int viewId) {
        activity.findViewById(viewId).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** The page the app asked for. */
    private static int page(Activity activity) {
        return activity.<ViewPager2>findViewById(R.id.pager).getCurrentItem();
    }

    /** The page the user really sees. */
    private static int pageOnScreen(Activity activity) {
        ViewPager2 pager = activity.findViewById(R.id.pager);
        RecyclerView list = (RecyclerView) pager.getChildAt(0);
        LinearLayoutManager layout = (LinearLayoutManager) list.getLayoutManager();
        return layout.findFirstCompletelyVisibleItemPosition();
    }

    private static String nextScreen(Activity activity) {
        Intent intent = shadowOf(activity).getNextStartedActivity();
        return intent.getComponent().getClassName();
    }
}
