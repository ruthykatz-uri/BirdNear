package com.yourname.birdnear.ui;

import android.app.Activity;
import android.content.Context;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;

/**
 * Says what is shared, and asks for "I agree" once. From then on every saved bird is shared by itself.
 * The welcome screens have a page with the same text.
 */
final class ShareNotice {

    private ShareNotice() {
    }

    /** @param answered runs after "I agree" or "Not now" */
    static void show(Activity activity, Runnable answered) {
        AppPreferences preferences = new AppPreferences(activity);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.share_notice_title)
                .setMessage(R.string.share_notice_text)
                .setPositiveButton(R.string.rules_agree, (dialog, which) -> {
                    preferences.setSharing(true);
                    answered.run();
                })
                .setNegativeButton(R.string.not_now, (dialog, which) -> {
                    preferences.setSharing(false);
                    answered.run();
                })
                .setNeutralButton(R.string.rules_title, (dialog, which) ->
                        showRules(activity, () -> show(activity, answered)))
                .setCancelable(false)
                .show();
    }

    static void showRules(Context context, Runnable closed) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.rules_title)
                .setMessage(R.string.rules_text)
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(dialog -> closed.run())
                .show();
    }
}
