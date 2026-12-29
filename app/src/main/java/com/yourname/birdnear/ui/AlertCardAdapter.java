package com.yourname.birdnear.ui;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.Distance;
import com.yourname.birdnear.data.LastSpotted;
import com.yourname.birdnear.databinding.ItemAlertBinding;

import java.util.List;

/** The row of cards at the bottom of the map: each bird of "My alerts", and when it was last seen. */
class AlertCardAdapter extends RecyclerView.Adapter<AlertCardAdapter.Card> {

    /** What the buttons of a card do. */
    interface Actions {
        void show(LastSpotted.Spot spot);

        void directions(LastSpotted.Spot spot);

        void about(LastSpotted.Spot spot);
    }

    static class Card extends RecyclerView.ViewHolder {
        final ItemAlertBinding binding;

        Card(ItemAlertBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private final Actions actions;
    private List<LastSpotted.Spot> spots = List.of();
    /** The user's place as {lat, lng}, or null. */
    private double[] here;

    AlertCardAdapter(Actions actions) {
        this.actions = actions;
    }

    void show(List<LastSpotted.Spot> newSpots, @Nullable double[] place) {
        spots = newSpots;
        here = place;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Card onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Card(ItemAlertBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Card card, int position) {
        LastSpotted.Spot spot = spots.get(position);
        Context context = card.itemView.getContext();
        card.binding.name.setText(spot.bird.getName(context.getString(R.string.language_code)));
        card.binding.details.setText(details(context, spot));
        card.binding.directions.setVisibility(spot.lat == null ? View.GONE : View.VISIBLE);
        card.itemView.setOnClickListener(view -> actions.show(spot));
        card.binding.directions.setOnClickListener(view -> actions.directions(spot));
        card.binding.about.setOnClickListener(view -> actions.about(spot));
    }

    private String details(Context context, LastSpotted.Spot spot) {
        if (spot.lat == null) {
            return context.getString(R.string.not_spotted);
        }
        String text = spot.seenAt == 0 ? context.getString(R.string.spotted)
                : context.getString(R.string.last_spotted, DateUtils.getRelativeTimeSpanString(
                        spot.seenAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        if (here == null) {
            return text;
        }
        float km = Distance.km(here[0], here[1], spot.lat, spot.lng);
        return text + "\n" + (km < 1
                ? context.getString(R.string.metres_away, Math.round(km * 100) * 10)
                : context.getString(R.string.km_away, km));
    }

    @Override
    public int getItemCount() {
        return spots.size();
    }
}
