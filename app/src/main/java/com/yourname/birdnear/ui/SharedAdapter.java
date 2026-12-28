package com.yourname.birdnear.ui;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.databinding.ItemSightingBinding;

import java.text.NumberFormat;
import java.util.List;
import java.util.function.Consumer;

/** The rows of the "Near me" and "World" lists. They look like the rows of the user's own list. */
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

    SharedAdapter(Consumer<SharedSighting> open) {
        this.open = open;
    }

    void setSightings(List<SharedSighting> newSightings) {
        sightings = newSightings;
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
        String when = DateUtils.getRelativeTimeSpanString(sighting.timestamp,
                System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
        row.binding.whenAndWhere.setText(sighting.userName == null ? when
                : context.getString(R.string.recent_line, when, sighting.userName));
        row.binding.sourceIcon.setImageResource(
                "PHOTO".equals(sighting.source) ? R.drawable.ic_camera : R.drawable.ic_mic);
        row.itemView.setOnClickListener(view -> open.accept(sighting));
    }

    @Override
    public int getItemCount() {
        return sightings.size();
    }
}
