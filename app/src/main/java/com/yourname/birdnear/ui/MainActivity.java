package com.yourname.birdnear.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.databinding.ActivityMainBinding;

/**
 * The main screen: a title on top, the four tabs at the bottom, and the chosen tab in between.
 *
 * <p>"extends AppCompatActivity" means this class starts with everything an Android screen can
 * already do, and we only write what is different.
 */
public class MainActivity extends AppCompatActivity {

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
        NavController navController = tabContent.getNavController();
        AppBarConfiguration tabs =
                new AppBarConfiguration.Builder(binding.bottomBar.getMenu()).build();
        NavigationUI.setupWithNavController(binding.toolbar, navController, tabs);
        NavigationUI.setupWithNavController(binding.bottomBar, navController);
    }
}
