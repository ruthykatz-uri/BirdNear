package com.yourname.birdnear.ui;

import android.graphics.Color;
import android.os.Build;
import android.view.View;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Android draws apps under the status bar, the navigation bar and the camera hole. These methods make
 * the bars look like part of the app, and keep everything important out from behind them.
 */
final class SystemBars {

    private SystemBars() {
    }

    /** Lets the colour of the screen show through the bars. Works in light and dark mode. */
    static void makeTransparent(ComponentActivity activity) {
        SystemBarStyle transparent = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT);
        EdgeToEdge.enable(activity, transparent, transparent);
        // Without this, Android 10 and newer put a strip in another colour behind the three buttons.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activity.getWindow().setNavigationBarContrastEnforced(false);
        }
    }

    /** Adds padding of exactly the size of the bars on all sides. */
    static void keepClear(View screen) {
        addPadding(screen, true);
    }

    /** For a screen with a bottom bar, which already adds the space at the bottom by itself. */
    static void keepClearOfTopAndSides(View screen) {
        addPadding(screen, false);
    }

    private static void addPadding(View screen, boolean includeBottom) {
        ViewCompat.setOnApplyWindowInsetsListener(screen, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, includeBottom ? bars.bottom : 0);
            return windowInsets;
        });
    }
}
