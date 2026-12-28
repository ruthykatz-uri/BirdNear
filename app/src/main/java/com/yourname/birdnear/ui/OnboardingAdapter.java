package com.yourname.birdnear.ui;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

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
        holder.binding.icon.setImageResource(page.icon());
        holder.binding.title.setText(page.title());
        holder.binding.text.setText(page.text());
    }

    static class PageHolder extends RecyclerView.ViewHolder {

        final ItemOnboardingPageBinding binding;

        PageHolder(ItemOnboardingPageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
