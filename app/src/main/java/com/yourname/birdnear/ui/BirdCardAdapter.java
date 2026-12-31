package com.yourname.birdnear.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.color.MaterialColors;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.PhotoFiles;
import com.yourname.birdnear.data.local.LifeListEntry;
import com.yourname.birdnear.databinding.ItemBirdCardBinding;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/** The collection: a card for every kind of bird the user has saved. */
class BirdCardAdapter extends RecyclerView.Adapter<BirdCardAdapter.Card> {

    static class Card extends RecyclerView.ViewHolder {
        final ItemBirdCardBinding binding;

        Card(ItemBirdCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private final PhotoFiles photoFiles;
    private final Consumer<String> openBird;
    private List<LifeListEntry> birds = List.of();

    /** @param openBird what to do when the user taps a card; it gets the species code */
    BirdCardAdapter(PhotoFiles photoFiles, Consumer<String> openBird) {
        this.photoFiles = photoFiles;
        this.openBird = openBird;
    }

    @SuppressLint("NotifyDataSetChanged")
    void show(List<LifeListEntry> newBirds) {
        birds = newBirds;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return birds.size();
    }

    @NonNull
    @Override
    public Card onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Card(ItemBirdCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Card card, int position) {
        LifeListEntry bird = birds.get(position);
        Context context = card.itemView.getContext();
        card.binding.name.setText(bird.getName(context.getString(R.string.language_code)));
        card.binding.times.setText(context.getString(R.string.times, bird.times));
        card.binding.times.setContentDescription(context.getResources()
                .getQuantityString(R.plurals.sighting_count, bird.times, bird.times));
        card.itemView.setOnClickListener(view -> openBird.accept(bird.speciesCode));

        // The user's own photo comes first, then the picture of the bird's page, then a drawing.
        ImageView picture = card.binding.picture;
        Glide.with(picture).clear(picture);
        File photo = bird.photoId == null ? null : photoFiles.get(bird.photoId);
        Object source = photo != null && photo.exists() ? photo : bird.imageUrl;
        int padding = 0;
        if (source == null) {
            padding = Math.round(20 * context.getResources().getDisplayMetrics().density);
            picture.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(picture,
                    com.google.android.material.R.attr.colorOnSecondaryContainer)));
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            picture.setImageResource(R.drawable.ic_bird);
        } else {
            picture.setImageTintList(null);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(picture).load(source).into(picture);
        }
        picture.setPadding(padding, padding, padding, padding);
    }
}
