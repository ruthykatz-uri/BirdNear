package com.yourname.birdnear.ui;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;
import com.yourname.birdnear.R;
import com.yourname.birdnear.background.NearbyCheckWorker;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.UserProfile;
import com.yourname.birdnear.databinding.FragmentSettingsBinding;

/** Account, sharing, alerts, how sure the app must be, and the language. */
public class SettingsFragment extends Fragment {

    private AppPreferences preferences;
    private FragmentSettingsBinding binding;

    private final ActivityResultLauncher<String> notificationQuestion = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::notificationsAnswered);

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.bind(view);
        preferences = new AppPreferences(requireContext());

        boolean online = Cloud.isConfigured();
        binding.notSetUp.setVisibility(online ? View.GONE : View.VISIBLE);
        // Without a server there is nothing to sign in to, so these controls are not shown.
        binding.onlineSection.setVisibility(online ? View.VISIBLE : View.GONE);

        binding.signInButton.setOnClickListener(button -> signInOrOut());
        binding.share.setChecked(preferences.isSharing());
        binding.share.setOnCheckedChangeListener((button, on) -> {
            if (on && !preferences.isSharing()) {
                agreeToRules();
            } else {
                preferences.setSharing(on);
            }
        });
        binding.deleteAccountButton.setOnClickListener(button -> confirmDeletion());
        binding.rulesButton.setOnClickListener(button -> openText(R.string.rules_title,
                R.string.rules_text));

        binding.alerts.setChecked(preferences.areAlertsOn());
        binding.alerts.setOnCheckedChangeListener((button, on) -> {
            preferences.setAlertsOn(on);
            alertsChanged();
            if (on && Build.VERSION.SDK_INT >= 33) {
                notificationQuestion.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });

        binding.radius.setValue(preferences.getAlertRadiusKm());
        showRadius(preferences.getAlertRadiusKm());
        binding.radius.addOnChangeListener((slider, value, fromUser) -> {
            preferences.setAlertRadiusKm((int) value);
            showRadius((int) value);
            if (fromUser) {
                alertsChanged();
            }
        });

        int percent = Math.round(preferences.getThreshold() * 100);
        binding.threshold.setValue(percent);
        showThreshold(percent);
        binding.threshold.addOnChangeListener((slider, value, fromUser) -> {
            preferences.setThresholdPercent((int) value);
            showThreshold((int) value);
        });

        int from = preferences.getListenFromHour();
        int to = preferences.getListenToHour();
        binding.hours.setValues((float) from, to == 0 || to == from ? 24f : (float) to);
        showHours(from, to);
        binding.hours.addOnChangeListener((slider, value, fromUser) -> {
            int start = Math.round(slider.getValues().get(0));
            int end = Math.round(slider.getValues().get(1));
            preferences.setListenHours(start % 24, end % 24);
            showHours(start % 24, end % 24);
        });

        String chosen = AppCompatDelegate.getApplicationLocales().toLanguageTags();
        // Android writes Hebrew as "he" or as the older "iw".
        binding.language.check(chosen.isEmpty() ? R.id.language_system
                : chosen.startsWith("en") ? R.id.language_english : R.id.language_hebrew);
        binding.languageSystem.setOnClickListener(button -> setLanguage(""));
        binding.languageEnglish.setOnClickListener(button -> setLanguage("en"));
        binding.languageHebrew.setOnClickListener(button -> setLanguage("iw"));

        binding.unblockButton.setEnabled(!preferences.getBlockedUsers().isEmpty());
        binding.unblockButton.setOnClickListener(button -> {
            preferences.unblockAll();
            button.setEnabled(false);
        });
        binding.privacyButton.setOnClickListener(button -> openText(R.string.privacy_title,
                R.string.privacy_text));
        binding.aboutButton.setOnClickListener(button -> openText(R.string.about_title,
                R.string.about_text));
        showAccount();
    }

    private void notificationsAnswered(boolean allowed) {
        if (allowed) {
            // Birds found while the question was open could not be announced yet.
            NearbyCheckWorker.checkNow(requireContext(), true);
        } else if (binding != null) {
            binding.alerts.setChecked(false);
            Snackbar.make(requireView(), R.string.notifications_needed, Snackbar.LENGTH_LONG)
                    .setAction(R.string.open_settings, button -> startActivity(
                            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts(
                                    "package", requireContext().getPackageName(), null))))
                    .show();
        }
    }

    /** Sharing starts only after the user read the rules and agreed to them. */
    private void agreeToRules() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.rules_title)
                .setMessage(R.string.rules_text)
                .setPositiveButton(R.string.rules_agree, (dialog, which) ->
                        preferences.setSharing(true))
                .setNegativeButton(android.R.string.cancel, null)
                .setOnDismissListener(dialog -> {
                    if (binding != null) {
                        binding.share.setChecked(preferences.isSharing());
                    }
                })
                .show();
    }

    private void confirmDeletion() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_account)
                .setMessage(R.string.delete_account_question)
                .setPositiveButton(R.string.delete_account, (dialog, which) -> deleteAccount())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void deleteAccount() {
        binding.deleteAccountButton.setEnabled(false);
        // Nothing new may be posted while the old posts are being deleted.
        boolean wasSharing = preferences.isSharing();
        preferences.setSharing(false);
        Account.delete(requireActivity(), problem -> {
            if (problem != null) {
                Log.w("SettingsFragment", "The account was not deleted", problem);
                preferences.setSharing(wasSharing);
            } else {
                preferences.setAlertsOn(false);
            }
            if (binding == null) {
                return;
            }
            binding.share.setChecked(preferences.isSharing());
            binding.alerts.setChecked(preferences.areAlertsOn());
            binding.deleteAccountButton.setEnabled(true);
            showAccount();
            Snackbar.make(requireView(), problem == null ? R.string.account_deleted
                    : R.string.account_not_deleted, Snackbar.LENGTH_LONG).show();
        });
    }

    private void openText(int title, int text) {
        TextFragment.open(NavHostFragment.findNavController(this), getString(title),
                getString(text));
    }

    private void showRadius(int km) {
        binding.radiusLabel.setText(getString(R.string.alert_radius, km));
    }

    private void showThreshold(int percent) {
        binding.thresholdLabel.setText(getString(R.string.threshold, percent));
    }

    private void showHours(int from, int to) {
        binding.hoursLabel.setText(from == to ? getString(R.string.hours_all_day)
                : getString(R.string.hours_between, from, to));
    }

    private void alertsChanged() {
        NearbyCheckWorker.schedule(requireContext());
        UserProfile.publish(requireContext());
    }

    /** Changes the language of this app only. Android restarts the screen with the new one. */
    private void setLanguage(String code) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code));
    }

    private void showAccount() {
        if (binding == null) {
            return;
        }
        boolean signedIn = Account.isSignedInWithGoogle();
        FirebaseUser user = Account.user();
        binding.account.setText(signedIn && user != null
                ? getString(R.string.signed_in_as, Account.name() != null
                        ? Account.name() : user.getEmail())
                : getString(R.string.signed_out));
        binding.signInButton.setText(signedIn ? R.string.sign_out : R.string.sign_in);
        binding.share.setEnabled(signedIn);
        binding.deleteAccountButton.setVisibility(signedIn ? View.VISIBLE : View.GONE);
    }

    private void signInOrOut() {
        binding.signInButton.setEnabled(false);
        if (Account.isSignedInWithGoogle()) {
            preferences.setSharing(false);
            binding.share.setChecked(false);
            Account.signOut().addOnCompleteListener(task -> signInFinished(null));
        } else {
            Account.signInWithGoogle(requireActivity(), this::signInFinished);
        }
    }

    private void signInFinished(@Nullable Exception problem) {
        if (binding == null) {
            return;
        }
        binding.signInButton.setEnabled(true);
        showAccount();
        if (problem != null) {
            Snackbar.make(requireView(), R.string.sign_in_failed, Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
