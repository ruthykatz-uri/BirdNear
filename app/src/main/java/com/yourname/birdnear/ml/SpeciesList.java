package com.yourname.birdnear.ml;

import android.content.Context;

import androidx.annotation.Nullable;

import com.yourname.birdnear.data.local.SpeciesEntity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The names that belong to the numbers of the models: score number 5 is about line 5 of species.txt.
 *
 * <p>A line looks like this: eBird code|scientific name|English name|Hebrew name. The code is missing
 * for sounds that are not birds, such as people, dogs and engines. The Hebrew name is missing when
 * BirdNET does not know one.
 */
public class SpeciesList {

    private final List<SpeciesEntity> species = new ArrayList<>();

    public SpeciesList(Context context) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("birdnet/species.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                species.add(read(line));
            }
        }
    }

    public int size() {
        return species.size();
    }

    /** The bird on this line, or null if the line is about another sound. */
    @Nullable
    public SpeciesEntity getBird(int line) {
        return species.get(line);
    }

    @Nullable
    private static SpeciesEntity read(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts[0].isEmpty()) {
            return null;
        }
        SpeciesEntity bird = new SpeciesEntity();
        bird.speciesCode = parts[0];
        bird.scientificName = parts[1];
        bird.nameEn = parts[2];
        bird.nameHe = parts[3].isEmpty() ? null : parts[3];
        return bird;
    }
}
