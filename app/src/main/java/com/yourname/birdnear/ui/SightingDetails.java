package com.yourname.birdnear.ui;

import android.content.Context;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.data.remote.SharedSightings;
import com.yourname.birdnear.databinding.SheetSightingBinding;

import java.io.File;

/**
 * A panel that slides up with one shared sighting: who, when and where, its photo or sound, and the
 * buttons to report it, to block its author, or to delete it if it is the user's own.
 */
final class SightingDetails {

    private SightingDetails() {
    }

    /** @param changed runs after the list should be filtered again, because someone was blocked */
    static void show(Fragment screen, SharedSighting sighting, ClipPlayer player,
            Runnable changed) {
        Context context = screen.requireContext();
        SheetSightingBinding binding =
                SheetSightingBinding.inflate(LayoutInflater.from(context));
        BottomSheetDialog sheet = new BottomSheetDialog(context);
        sheet.setContentView(binding.getRoot());

        String language = context.getString(R.string.language_code);
        binding.birdName.setText(sighting.name(language));
        StringBuilder details = new StringBuilder(DateUtils.formatDateTime(context,
                sighting.timestamp, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME));
        if (sighting.userName != null) {
            details.append('\n').append(context.getString(R.string.seen_by, sighting.userName));
        }
        if (sighting.lat != null) {
            details.append('\n').append(context.getString(R.string.about_here,
                    sighting.lat, sighting.lng));
        }
        binding.details.setText(details);
        binding.aboutButton.setOnClickListener(button -> {
            sheet.dismiss();
            BirdInfoFragment.open(NavHostFragment.findNavController(screen), sighting.speciesCode);
        });

        if (sighting.photoUrl != null) {
            download(context, sighting.photoUrl, sighting.id + ".jpg", file -> {
                binding.photo.setVisibility(View.VISIBLE);
                Glide.with(binding.photo).load(file).into(binding.photo);
            });
        }
        binding.playButton.setVisibility(sighting.audioUrl != null ? View.VISIBLE : View.GONE);
        binding.playButton.setOnClickListener(button ->
                download(context, sighting.audioUrl, sighting.id + ".wav", player::play));

        FirebaseUser user = Account.user();
        boolean mine = user != null && user.getUid().equals(sighting.userId);
        binding.deleteButton.setVisibility(mine ? View.VISIBLE : View.GONE);
        binding.reportButton.setVisibility(mine ? View.GONE : View.VISIBLE);
        binding.blockButton.setVisibility(mine ? View.GONE : View.VISIBLE);
        binding.deleteButton.setOnClickListener(button -> SharedSightings.delete(sighting)
                .addOnSuccessListener(done -> sheet.dismiss())
                .addOnFailureListener(e -> say(binding, R.string.action_failed)));
        binding.reportButton.setOnClickListener(button -> report(context, binding, sighting, () -> {
            new AppPreferences(context).addReportedPost(sighting.id);
            binding.reportButton.setVisibility(View.GONE);
            changed.run();
        }));
        binding.blockButton.setOnClickListener(button -> {
            new AppPreferences(context).block(sighting.userId);
            sheet.dismiss();
            changed.run();
        });
        sheet.show();
    }

    private static void report(Context context, SheetSightingBinding binding,
            SharedSighting sighting, Runnable reported) {
        if (!Account.isSignedInWithGoogle()) {
            say(binding, R.string.sign_in_to_report);
            return;
        }
        String[] reasons = {"wrong", "abusive", "sensitive"};
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.report_title)
                .setItems(R.array.report_reasons, (dialog, which) ->
                        SharedSightings.report(sighting.id, reasons[which])
                                .addOnSuccessListener(done -> {
                                    say(binding, R.string.report_sent);
                                    reported.run();
                                })
                                // The server refuses a second report of the same post.
                                .addOnFailureListener(e -> say(binding, R.string.action_failed)))
                .show();
    }

    private static void say(SheetSightingBinding binding, int text) {
        Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
    }

    private interface FileReady {
        void use(File file);
    }

    private static void download(Context context, String path, String name, FileReady ready) {
        File file = new File(context.getCacheDir(), "shared-" + name);
        if (file.exists()) {
            ready.use(file);
            return;
        }
        // It gets its real name only when it is complete.
        File partial = new File(context.getCacheDir(),
                "partial-" + java.util.UUID.randomUUID() + "-" + name);
        SharedSightings.download(path, partial)
                .addOnSuccessListener(done -> {
                    if (partial.renameTo(file) || file.exists()) {
                        ready.use(file);
                    }
                })
                .addOnFailureListener(e -> {
                    partial.delete();
                    Log.w("SightingDetails", "Could not download", e);
                });
    }
}
