package com.yourname.birdnear.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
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

    // The columns below were added in week 3, in version 2 of the database.

    /** A short text in Hebrew. {@link #description} is the English one. */
    public String descriptionHe;
    /** Who recorded the sound sample, and under which licence. */
    public String soundCredit;
    /** When the text and picture were fetched from Wikipedia, or 0 if they were not. */
    @ColumnInfo(defaultValue = "0")
    public long infoFetchedAt;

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
