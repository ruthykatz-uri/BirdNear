package com.yourname.birdnear.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One bird, seen or heard at one moment.
 *
 * <p>{@code @Entity} tells Room to turn this class into a table: every field is a column, and every
 * SightingEntity object is a row. Fields marked {@code @Nullable} may be empty.
 */
@Entity(tableName = "sightings", indices = @Index("timestamp"))
public class SightingEntity {

    /** Text instead of a running number, so sightings from different phones never share an id. */
    @PrimaryKey
    @NonNull
    public String id = "";

    /** The bird's eBird code, for example "hoopoe". Matches {@link SpeciesEntity#speciesCode}. */
    @NonNull
    public String speciesCode = "";

    @NonNull
    public String scientificName = "";

    /** How sure the identification is, from 0 to 1. */
    public float confidence;

    @NonNull
    public SightingSource source = SightingSource.MANUAL;

    /** Milliseconds since January 1, 1970, which is how Java usually stores a moment in time. */
    public long timestamp;

    // The place is empty when the user did not allow location. That is why these are "Double", an
    // object that can be null, and not "double", a plain number that always has a value.
    @Nullable
    public Double lat;
    @Nullable
    public Double lng;

    // The fields below stay empty until sightings are shared online (weeks 4-5). They are here
    // already so the table does not have to change then.
    @Nullable
    public String geohash;
    @Nullable
    public String userId;
    @Nullable
    public String photoUrl;
    @Nullable
    public String audioUrl;
    public boolean isPublic;
    public int reportCount;
}
