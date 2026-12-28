package com.yourname.birdnear.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** One kind of bird, with its names. Many sightings can point to the same species. */
@Entity(tableName = "species")
public class SpeciesEntity {

    @PrimaryKey
    @NonNull
    public String speciesCode = "";

    @NonNull
    public String scientificName = "";

    @NonNull
    public String nameEn = "";

    /** Empty for birds that have no Hebrew name in our data. */
    @Nullable
    public String nameHe;

    // Filled from Wikipedia in week 3.
    @Nullable
    public String description;
    @Nullable
    public String imageUrl;
    @Nullable
    public String imageCredit;
    @Nullable
    public String soundUrl;

    /**
     * The name to show on screen.
     *
     * @param language "he" for Hebrew, anything else for English
     */
    @NonNull
    public String getName(@NonNull String language) {
        if (language.equals("he") && nameHe != null) {
            return nameHe;
        }
        return nameEn;
    }
}
