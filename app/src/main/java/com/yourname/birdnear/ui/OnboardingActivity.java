package com.yourname.birdnear.ui;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.databinding.ActivityOnboardingBinding;

import java.util.List;

/**
 * The welcome screens of the first launch: three slides about the app, then one page for each
 * permission with the reason it is needed. Every permission can be refused, and the app still opens.
 */
public class OnboardingActivity extends AppCompatActivity {

    private final List<OnboardingPage> pages = OnboardingPage.createAll();

    private ActivityOnboardingBinding binding;

    /** Opens Android's own permission question. The code after the arrow runs when it closes. */
    private final ActivityResultLauncher<String[]> permissionQuestion = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), answers -> {
                // Yes or no, we go on. No answers at all means the question was interrupted, so the
                // user stays on the page and can try again.
                if (Boolean.TRUE.equals(answers.get(Manifest.permission.POST_NOTIFICATIONS))) {
                    // The page asked about alerts of birds nearby, so "yes" turns them on.
                    new AppPreferences(this).setAlertsOn(true);
                }
                if (!answers.isEmpty()) {
                    goForward();
                }
            });

    /** Makes the back gesture go one page back. On the first page it closes the app as usual. */
    private final OnBackPressedCallback goBackOnePage = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            binding.pager.setCurrentItem(binding.pager.getCurrentItem() - 1);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        SystemBars.makeTransparent(this);
        setContentView(binding.getRoot());
        SystemBars.keepClear(binding.getRoot());

        binding.progress.setMax(pages.size());
        binding.pager.setAdapter(new OnboardingAdapter(pages));
        binding.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateControls(position);
            }
        });
        binding.mainButton.setOnClickListener(view -> onMainButton());
        binding.secondButton.setOnClickListener(view -> onSecondButton());
        getOnBackPressedDispatcher().addCallback(this, goBackOnePage);
    }

    /** Matches the progress line, the buttons and the back gesture to the page on screen. */
    private void updateControls(int position) {
        OnboardingPage page = pages.get(position);
        binding.progress.setProgressCompat(position + 1, true);
        binding.mainButton.setText(page.button());
        binding.secondButton.setText(page.asksPermission() || page.isAboutSharing()
                ? R.string.not_now : R.string.skip);
        goBackOnePage.setEnabled(position > 0);
    }

    /** "Next" on a slide, "I agree" on the page about sharing, "Allow" on a permission page. */
    private void onMainButton() {
        OnboardingPage page = currentPage();
        if (page.asksPermission()) {
            permissionQuestion.launch(page.permissions());
        } else {
            if (page.isAboutSharing()) {
                new AppPreferences(this).setSharing(true);
            }
            goForward();
        }
    }

    /** "Skip" on a slide jumps to the first page that asks something. "Not now" goes on. */
    private void onSecondButton() {
        if (currentPage().asksPermission()) {
            goForward();
        } else if (currentPage().isAboutSharing()) {
            new AppPreferences(this).setSharing(false);
            goForward();
        } else {
            int position = 0;
            while (!pages.get(position).isAboutSharing() && !pages.get(position).asksPermission()) {
                position++;
            }
            // "false" means without sliding: a slide over several pages can miss on a slow phone.
            binding.pager.setCurrentItem(position, false);
        }
    }

    private OnboardingPage currentPage() {
        return pages.get(binding.pager.getCurrentItem());
    }

    /** Shows the next page. After the last one, remembers that we are done and opens the app. */
    private void goForward() {
        int next = binding.pager.getCurrentItem() + 1;
        if (next < pages.size()) {
            binding.pager.setCurrentItem(next);
        } else if (!isFinishing()) {
            new AppPreferences(this).setOnboardingDone();
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }
    }
}
