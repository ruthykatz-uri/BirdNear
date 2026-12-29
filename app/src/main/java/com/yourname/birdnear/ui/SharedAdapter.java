package com.yourname.birdnear.ui;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.Distance;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.databinding.ItemSightingBinding;

import java.text.NumberFormat;
import java.util.List;
import java.util.function.Consumer;

/**
 * The rows of the "Near me" and "World" lists and of the Alerts tab. They look like the rows of the
 * user's own list.
 */
class SharedAdapter extends RecyclerView.Adapter<SharedAdapter.Row> {

    static class Row extends RecyclerView.ViewHolder {
        final ItemSightingBinding binding;

        Row(ItemSightingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private final Consumer<SharedSighting> open;
    private List<SharedSighting> sightings = List.of();
    /** The user's place as {lat, lng}, or null to leave out how far the birds are. */
    private double[] here;

    SharedAdapter(Consumer<SharedSighting> open) {
        this.open = open;
    }

    void setSightings(List<SharedSighting> newSightings) {
        setSightings(newSightings, null);
    }

    void setSightings(List<SharedSighting> newSightings, @Nullable double[] place) {
        sightings = newSightings;
        here = place;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Row onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Row(ItemSightingBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Row row, int position) {
        SharedSighting sighting = sightings.get(position);
        Context context = row.itemView.getContext();
        row.binding.birdName.setText(sighting.name(context.getString(R.string.language_code)));
        row.binding.scientificName.setText(sighting.scientificName);
        row.binding.confidence.setText(
                NumberFormat.getPercentInstance().format(sighting.confidence));
        // The clock of the other phone may be a little ahead, which would read "in 2 minutes".
        long now = System.currentTimeMillis();
        String line = DateUtils.getRelativeTimeSpanString(Math.min(sighting.timestamp, now), now,
                DateUtils.MINUTE_IN_MILLIS).toString();
        if (sighting.userName != null) {
            line = context.getString(R.string.recent_line, line, sighting.userName);
        }
        if (here != null && sighting.lat != null && sighting.lng != null) {
            line = context.getString(R.string.recent_line, line, distance(context, sighting));
        }
        row.binding.whenAndWhere.setText(line);
        row.binding.sourceIcon.setImageResource(
                "PHOTO".equals(sighting.source) ? R.drawable.ic_camera : R.drawable.ic_mic);
        row.itemView.setOnClickListener(view -> open.accept(sighting));
    }

    /** Shared places are rounded to about 1 km, so metres would promise too much. */
    private String distance(Context context, SharedSighting sighting) {
        float km = Distance.km(here[0], here[1], sighting.lat, sighting.lng);
        return km < 1 ? context.getString(R.string.alert_radius, 1)
                : context.getString(R.string.km_away, km);
    }

    @Override
    public int getItemCount() {
        return sightings.size();
    }
}
