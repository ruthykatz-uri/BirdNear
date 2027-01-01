package com.yourname.birdnear.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import androidx.transition.TransitionManager;

import com.yourname.birdnear.R;
import com.yourname.birdnear.background.NearbyCheckWorker;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.data.remote.SharedSightings;
import com.yourname.birdnear.data.remote.UserProfile;
import com.yourname.birdnear.databinding.ActivityMainBinding;

import java.util.HashSet;
import java.util.Set;

/**
 * The main screen: a title on top, the five tabs at the bottom, and the chosen tab in between.
 *
 * <p>"extends AppCompatActivity" means this class starts with everything an Android screen can
 * already do, and we only write what is different.
 */
public class MainActivity extends AppCompatActivity {

    /** A notification puts the code of its bird here, to open the bird's page. */
    public static final String EXTRA_SPECIES_CODE = "speciesCode";

    /** Posts that were already checked for an alert while the app runs. */
    private static final Set<String> knownPosts = new HashSet<>();

    private NavController navController;

    /** Android calls this when the screen is created. It is where every screen starts. */
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // On the first launch, open the welcome screens instead. They come back here at the end.
        if (!new AppPreferences(this).isOnboardingDone()) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        // "inflate" turns activity_main.xml into real views. The binding object holds them, so the
        // view with the id bottom_bar is binding.bottomBar.
        ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
        SystemBars.makeTransparent(this);
        setContentView(binding.getRoot());
        SystemBars.keepClearOfTopAndSides(binding.getRoot());

        // The controller swaps the fragments when a tab is tapped, and updates the title.
        NavHostFragment tabContent = binding.tabContent.getFragment();
        navController = tabContent.getNavController();
        AppBarConfiguration tabs =
                new AppBarConfiguration.Builder(binding.bottomBar.getMenu()).build();
        NavigationUI.setupWithNavController(binding.toolbar, navController, tabs);
        // The line above slides the title when the back arrow goes away. Hebrew titles lost their first
        // letters in that, so the title moves at once instead.
        navController.addOnDestinationChangedListener((controller, destination, arguments) ->
                TransitionManager.endTransitions(binding.toolbar));
        NavigationUI.setupWithNavController(binding.bottomBar, navController);
        // The line above marks a tab only when the tab itself is shown, and not when it comes back with
        // a page that was left open in it.
        navController.addOnDestinationChangedListener((controller, destination, arguments) ->
                openTab(binding.bottomBar.getMenu()).setChecked(true));

        // The settings button on the top bar, hidden while the settings are open.
        binding.toolbar.inflateMenu(R.menu.top_bar);
        binding.toolbar.setOnMenuItemClickListener(
                item -> NavigationUI.onNavDestinationSelected(item, navController));
        navController.addOnDestinationChangedListener((controller, destination, arguments) ->
                binding.toolbar.getMenu().findItem(R.id.settings).setVisible(
                        destination.getId() != R.id.settings
                                && destination.getId() != R.id.text_page));

        // Alerts that are on are scheduled again, in case the phone was restarted or updated.
        if (new AppPreferences(this).areAlertsOn()) {
            NearbyCheckWorker.schedule(this);
            if (savedInstanceState == null) { // Not when the phone is only turned.
                NearbyCheckWorker.checkNow(this, false);
            }
            UserProfile.publish(this);
        }
        alertWhileOpen();
        // Whoever installed the app before sharing was automatic did not see the welcome page about it.
        if (Cloud.isConfigured() && !new AppPreferences(this).wasAskedToShare()) {
            ShareNotice.show(this, () -> { });
        }
        if (savedInstanceState == null) {
            openBird(getIntent());
        }
    }

    /** The tab whose page is on the screen. The first tab is always at the bottom of the open pages. */
    private MenuItem openTab(Menu tabs) {
        for (int i = 1; i < tabs.size(); i++) {
            try {
                navController.getBackStackEntry(tabs.getItem(i).getItemId());
                return tabs.getItem(i);
            } catch (IllegalArgumentException notOpen) {
                // Another tab is.
            }
        }
        return tabs.getItem(0);
    }

    /** While the app is on the screen, a bird that somebody shares is announced within seconds. */
    private void alertWhileOpen() {
        if (!Cloud.isConfigured()) {
            return;
        }
        SharedSightings.watchRecent(15 * 60 * 1000).observe(this, sightings -> {
            boolean news = false;
            for (SharedSighting sighting : sightings) {
                news |= knownPosts.add(sighting.id);
            }
            if (news && new AppPreferences(this).areAlertsOn()) {
                NearbyCheckWorker.checkNow(this, false);
            }
        });
    }

    /** Android calls this when a notification is tapped while the app is already open. */
    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        openBird(intent);
    }

    private void openBird(Intent intent) {
        String code = intent.getStringExtra(EXTRA_SPECIES_CODE);
        if (code != null && navController != null) {
            BirdInfoFragment.open(navController, code);
        }
    }
}
