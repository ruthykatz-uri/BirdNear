package com.yourname.birdnear.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.game.Explore;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.databinding.ItemAlertBinding;

import java.util.List;
import java.util.function.Consumer;

/**
 * The cards of the game's map: birds that other people heard around here. There is no "Directions"
 * button on purpose: the place is only a rough one, and could be somebody's garden.
 */
class ExploreCardAdapter extends RecyclerView.Adapter<AlertCardAdapter.Card> {

    private final Consumer<Explore.Nearby> show;
    private final Consumer<String> about;
    private List<Explore.Nearby> birds = List.of();

    /**
     * @param show  what to do when a card is tapped
     * @param about what to do for "About"; it gets the species code
     */
    ExploreCardAdapter(Consumer<Explore.Nearby> show, Consumer<String> about) {
        this.show = show;
        this.about = about;
    }

    @SuppressLint("NotifyDataSetChanged")
    void show(List<Explore.Nearby> newBirds) {
        birds = newBirds;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AlertCardAdapter.Card onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new AlertCardAdapter.Card(ItemAlertBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull AlertCardAdapter.Card card, int position) {
        Explore.Nearby bird = birds.get(position);
        Context context = card.itemView.getContext();
        card.binding.name.setText(
                bird.sighting().name(context.getString(R.string.language_code)));
        card.binding.details.setText(details(context, bird));
        card.binding.directions.setVisibility(View.GONE);
        card.itemView.setOnClickListener(view -> show.accept(bird));
        card.binding.about.setOnClickListener(
                view -> about.accept(bird.sighting().speciesCode));
    }

    private static String details(Context context, Explore.Nearby bird) {
        long now = System.currentTimeMillis();
        // The clock of the other phone may be a little ahead.
        CharSequence when = DateUtils.getRelativeTimeSpanString(
                Math.min(now, bird.sighting().timestamp), now, DateUtils.MINUTE_IN_MILLIS);
        return (bird.isNew() ? context.getString(R.string.explore_new, Game.NEW_KIND)
                : context.getString(R.string.explore_have)) + "\n"
                + (bird.km() < 1 ? context.getString(R.string.explore_close, when)
                : context.getString(R.string.explore_far, Math.round(bird.km()), when));
    }

    @Override
    public int getItemCount() {
        return birds.size();
    }
}
