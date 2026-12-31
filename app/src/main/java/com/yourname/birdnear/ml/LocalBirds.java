package com.yourname.birdnear.ml;

import android.content.Context;

import com.yourname.birdnear.data.PublicPlace;
import com.yourname.birdnear.data.local.SpeciesEntity;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The birds that people usually find in one area at this time of the year, the most common first. */
public final class LocalBirds {

    /** Below this chance a bird is not common enough to send somebody looking for it. */
    static final float COMMON = 0.1f;

    private LocalBirds() {
    }

    /** Call on a background thread: it opens a model of 14 MB. Works without internet. */
    public static List<SpeciesEntity> find(Context context, double lat, double lng, LocalDate date)
            throws IOException {
        SpeciesList species = new SpeciesList(context);
        try (LocationFilter filter = new LocationFilter(context)) {
            return pick(species, filter.chances(lat, lng, date));
        }
    }

    /** Birds that people disturb are left out, however common they are. */
    static List<SpeciesEntity> pick(SpeciesList species, float[] chances) {
        List<Integer> lines = new ArrayList<>();
        for (int i = 0; i < Math.min(chances.length, species.size()); i++) {
            SpeciesEntity bird = species.getBird(i);
            if (bird != null && chances[i] >= COMMON
                    && !PublicPlace.isSensitive(bird.speciesCode)) {
                lines.add(i);
            }
        }
        lines.sort(Comparator.comparingDouble(line -> -chances[line]));
        List<SpeciesEntity> birds = new ArrayList<>();
        for (int line : lines) {
            birds.add(species.getBird(line));
        }
        return birds;
    }
}
