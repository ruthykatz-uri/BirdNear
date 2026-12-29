package com.yourname.birdnear.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.text.BidiFormatter;
import android.text.TextDirectionHeuristics;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.PhotoFiles;
import com.yourname.birdnear.data.SoundClips;
import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.local.SightingSource;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.databinding.ItemSightingBinding;

import java.io.File;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Turns sightings into rows. The list on screen asks the adapter for a row only when it is about to
 * become visible, and reuses rows that scrolled away, so even thousands of sightings scroll smoothly.
 */
class SightingAdapter extends RecyclerView.Adapter<SightingAdapter.RowHolder> {

    private final SoundClips soundClips;
    private final Consumer<File> playSound;
    private final PhotoFiles photoFiles;
    private final Consumer<String> openBird;
    private final Consumer<SightingEntity> askToDelete;
    private List<SightingWithSpecies> sightings = List.of();

    /**
     * @param playSound what to do when the user taps the icon of a sighting that has a sound
     * @param openBird  what to do when the user taps a sighting; it gets the species code
     * @param askToDelete what to do when the user holds a finger on a sighting
     */
    SightingAdapter(SoundClips soundClips, PhotoFiles photoFiles, Consumer<File> playSound,
            Consumer<String> openBird, Consumer<SightingEntity> askToDelete) {
        this.soundClips = soundClips;
        this.photoFiles = photoFiles;
        this.playSound = playSound;
        this.openBird = openBird;
        this.askToDelete = askToDelete;
    }

    /** Replaces the whole list, so redrawing all of it is right and the warning can be ignored. */
    @SuppressLint("NotifyDataSetChanged")
    void setSightings(List<SightingWithSpecies> sightings) {
        this.sightings = sightings;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return sightings.size();
    }

    /** Creates a new, empty row. */
    @NonNull
    @Override
    public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new RowHolder(ItemSightingBinding.inflate(inflater, parent, false));
    }

    /** Fills a row with the sighting at the given position. */
    @Override
    public void onBindViewHolder(@NonNull RowHolder holder, int position) {
        SightingWithSpecies item = sightings.get(position);
        holder.show(item);
        holder.itemView.setOnClickListener(
                view -> openBird.accept(item.sighting.speciesCode));
        holder.itemView.setOnLongClickListener(view -> {
            askToDelete.accept(item.sighting);
            return true;
        });

        File photo = photoFiles.get(item.sighting.id);
        if (photo.exists()) {
            holder.showPhoto(photo);
        }

        File sound = soundClips.get(item.sighting.id);
        if (sound.exists()) {
            holder.showPlayButton(view -> playSound.accept(sound));
        }
    }

    /** One row on the screen. */
    static class RowHolder extends RecyclerView.ViewHolder {

        private final ItemSightingBinding binding;
        private final ColorStateList iconTint;
        private final int iconPadding;

        RowHolder(ItemSightingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            iconTint = binding.sourceIcon.getImageTintList();
            iconPadding = binding.sourceIcon.getPaddingLeft();
        }

        void show(SightingWithSpecies item) {
            Context context = itemView.getContext();
            SightingEntity sighting = item.sighting;

            binding.birdName.setText(item.getBirdName(context.getString(R.string.language_code)));
            binding.scientificName.setText(sighting.scientificName);
            binding.whenAndWhere.setText(whenAndWhere(context, sighting));

            // A switch picks one value for each possible source.
            binding.sourceIcon.setImageResource(switch (sighting.source) {
                case SOUND -> R.drawable.ic_mic;
                case PHOTO -> R.drawable.ic_camera;
                case MANUAL -> R.drawable.ic_edit;
            });
            binding.sourceIcon.setContentDescription(context.getString(switch (sighting.source) {
                case SOUND -> R.string.source_sound;
                case PHOTO -> R.string.source_photo;
                case MANUAL -> R.string.source_manual;
            }));

            // Rows are reused, so the photo and the tap of the previous sighting must be removed.
            Glide.with(binding.sourceIcon).clear(binding.sourceIcon);
            binding.sourceIcon.setImageTintList(iconTint);
            binding.sourceIcon.setPadding(iconPadding, iconPadding, iconPadding, iconPadding);
            binding.sourceIcon.setOnClickListener(null);
            binding.sourceIcon.setClickable(false);

            // A bird the user added by hand was not guessed, so it has no percentage.
            String percent = NumberFormat.getPercentInstance().format(sighting.confidence);
            binding.confidence.setText(percent);
            binding.confidence.setContentDescription(
                    context.getString(R.string.confidence_description, percent));
            binding.confidence.setVisibility(
                    sighting.source == SightingSource.MANUAL ? View.GONE : View.VISIBLE);
        }

        void showPhoto(File photo) {
            binding.sourceIcon.setImageTintList(null);
            binding.sourceIcon.setPadding(0, 0, 0, 0);
            Glide.with(binding.sourceIcon).load(photo).circleCrop().into(binding.sourceIcon);
        }

        void showPlayButton(View.OnClickListener onTap) {
            binding.sourceIcon.setImageResource(R.drawable.ic_play);
            binding.sourceIcon.setContentDescription(
                    itemView.getContext().getString(R.string.play_sound));
            binding.sourceIcon.setOnClickListener(onTap);
        }

        /** For example "Dec 28, 8:10 AM · 32.103, 34.817", or only the time without a place. */
        private static String whenAndWhere(Context context, SightingEntity sighting) {
            String when = DateUtils.formatDateTime(context, sighting.timestamp,
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_ALL);
            if (sighting.lat == null || sighting.lng == null) {
                return when;
            }
            // \u00A0 is a space that a line never breaks at, so the two numbers stay together.
            String where = String.format(Locale.US, "%.3f,\u00A0%.3f", sighting.lat, sighting.lng);
            // Keeps the two numbers in the right order inside a Hebrew sentence.
            where = BidiFormatter.getInstance().unicodeWrap(where, TextDirectionHeuristics.LTR);
            return when + " · " + where;
        }
    }
}
