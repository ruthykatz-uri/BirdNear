package com.yourname.birdnear.data.game;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.yourname.birdnear.data.local.SightingSource;

/** What the game needs to know about one saved bird. The names match the columns of the query. */
public class Find {
    @NonNull
    public String speciesCode = "";
    /** Milliseconds since 1970. */
    public long timestamp;
    @Nullable
    public Double lat;
    @Nullable
    public Double lng;
    @NonNull
    public SightingSource source = SightingSource.MANUAL;
}
