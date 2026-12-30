package com.yourname.birdnear.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.yourname.birdnear.R;
import com.yourname.birdnear.databinding.ItemOnboardingPageBinding;

import java.util.List;

/** Turns the welcome pages into views that can be swiped. */
class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.PageHolder> {

    private final List<OnboardingPage> pages;

    OnboardingAdapter(List<OnboardingPage> pages) {
        this.pages = pages;
    }

    @Override
    public int getItemCount() {
        return pages.size();
    }

    @NonNull
    @Override
    public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new PageHolder(ItemOnboardingPageBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        OnboardingPage page = pages.get(position);
        ImageView icon = holder.binding.icon;
        // The bird is a whole picture with its own colours. The others are line drawings, which get
        // one colour and room around them.
        boolean picture = page.icon() == R.drawable.welcome_bird;
        int padding = picture ? 0
                : Math.round(40 * icon.getResources().getDisplayMetrics().density);
        icon.setPadding(padding, padding, padding, padding);
        if (picture) {
            icon.setImageTintList(null);
        } else {
            icon.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(icon,
                    com.google.android.material.R.attr.colorOnSecondaryContainer)));
        }
        icon.setImageResource(page.icon());
        holder.binding.title.setText(page.title());
        holder.binding.text.setText(page.text());
        holder.binding.rulesButton.setVisibility(page.isAboutSharing() ? View.VISIBLE : View.GONE);
        holder.binding.rulesButton.setOnClickListener(button ->
                ShareNotice.showRules(button.getContext(), () -> { }));
    }

    static class PageHolder extends RecyclerView.ViewHolder {

        final ItemOnboardingPageBinding binding;

        PageHolder(ItemOnboardingPageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
