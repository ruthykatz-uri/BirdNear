package com.yourname.birdnear.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.game.Find;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.SightingSource;
import com.yourname.birdnear.data.local.SpeciesEntity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.ZoneOffset;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class GameFragmentTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final AppPreferences preferences = new AppPreferences(context);

    @Before
    public void finishWelcomeScreens() {
        preferences.setOnboardingDone();
        preferences.setSharing(false);
        ShadowDialog.reset();
    }

    @Test
    public void howToPlaySafelyIsShownOnceBeforeTheGame() {
        openGame();
        AlertDialog notice = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(notice.isShowing());
        assertFalse(preferences.wasSafetyShown());
        notice.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(preferences.wasSafetyShown());

        ShadowDialog.reset();
        openGame();
        assertNull(ShadowDialog.getLatestDialog());
    }

    @Test
    public void aNewPlayerSeesAnEggThreeGoalsAndAllBadges() {
        preferences.setSafetyShown();
        MainActivity activity = openGame();
        assertEquals("Level 1", text(activity, R.id.level));
        assertEquals("Egg · 0 points", text(activity, R.id.stage));
        assertEquals(3, activity.<ViewGroup>findViewById(R.id.goals).getChildCount());
        assertEquals(Badge.values().length,
                activity.<ViewGroup>findViewById(R.id.badges).getChildCount());
        assertEquals(context.getString(R.string.collection_empty),
                text(activity, R.id.collection_note));
        // Without a place nobody knows which birds live here.
        assertEquals(View.GONE, activity.findViewById(R.id.find_row).getVisibility());
        assertEquals(context.getString(R.string.find_need_place), text(activity, R.id.find_note));
    }

    @Test
    @Config(qualifiers = "iw")
    public void theGameIsInHebrewOnAHebrewPhone() {
        preferences.setSafetyShown();
        MainActivity activity = openGame();
        assertEquals("רמה 1", text(activity, R.id.level));
        assertEquals("ביצה · 0 נקודות", text(activity, R.id.stage));
    }

    /** The lines of the window must add up to the points that the bird brought. */
    @Test
    public void theRewardWindowListsAllPoints() {
        Game.Reward reward = Game.reward(List.of(), hoopoe(32.1), ZoneOffset.UTC);
        AlertDialog window = showReward(reward);
        assertEquals("New in your collection", text(window, R.id.title));
        assertEquals("New kind: +100\nNew place: +30\nSave a bird: +20\n"
                + "Save a bird in a new place: +20\nYou reached level 2\nBadge earned: First bird",
                text(window, R.id.lines));
        assertEquals(170, reward.points());
    }

    /** A known bird can bring nothing but a badge, and that is worth the window too. */
    @Test
    public void theRewardWindowOpensForABadgeAlone() {
        AlertDialog window = showReward(Game.reward(List.of(hoopoe(32.1), hoopoe(32.2)), hoopoe(32.3),
                ZoneOffset.UTC));
        assertEquals("New badge", text(window, R.id.title));
        assertEquals("New place: +30\nBadge earned: 3 places", text(window, R.id.lines));
    }

    private static Find hoopoe(double lat) {
        Find find = new Find();
        find.speciesCode = "hoopoe";
        find.source = SightingSource.SOUND;
        find.lat = lat;
        find.lng = 34.8;
        return find;
    }

    private AlertDialog showReward(Game.Reward reward) {
        assertTrue(RewardDialog.isWorthIt(reward));
        SpeciesEntity bird = new SpeciesEntity();
        bird.nameEn = "Eurasian Hoopoe";
        preferences.setSafetyShown();
        RewardDialog.show(openGame(), bird, reward, () -> { });
        shadowOf(Looper.getMainLooper()).idle();
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    private static String text(AlertDialog window, int id) {
        return window.<TextView>findViewById(id).getText().toString();
    }

    private static MainActivity openGame() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        activity.<BottomNavigationView>findViewById(R.id.bottom_bar)
                .setSelectedItemId(R.id.tab_game);
        shadowOf(Looper.getMainLooper()).idle();
        return activity;
    }

    private static String text(MainActivity activity, int id) {
        return activity.<TextView>findViewById(id).getText().toString();
    }
}
