package com.yourname.birdnear.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Embedded;
import androidx.room.Relation;

/** A sighting together with the bird it points to, which is what a row in the list needs. */
public class SightingWithSpecies {

    @Embedded
    @NonNull
    public SightingEntity sighting = new SightingEntity();

    /** Room looks this up by itself, by matching the two speciesCode columns. */
    @Relation(parentColumn = "speciesCode", entityColumn = "speciesCode")
    @Nullable
    public SpeciesEntity species;

    /** The bird's name in the given language, or its scientific name if we don't know the bird. */
    @NonNull
    public String getBirdName(@NonNull String language) {
        return species == null ? sighting.scientificName : species.getName(language);
    }
}
