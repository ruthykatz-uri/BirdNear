package com.yourname.birdnear.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * A bird in "My alerts": the app told the user about it, or the user added it from its page. The row
 * remembers where the bird was last reported.
 */
@Entity(tableName = "alert_birds")
public class AlertBird {

    @PrimaryKey
    @NonNull
    public String speciesCode = "";

    @NonNull
    public String nameEn = "";

    @Nullable
    public String nameHe;

    /** Where the last report was, or null if there was none with a place. */
    @Nullable
    public Double lat;
    @Nullable
    public Double lng;

    /** When that report was, or 0. */
    public long seenAt;

    /** When the bird got into the list, or was last announced. */
    public long addedAt;

    @NonNull
    public String getName(@NonNull String language) {
        if (language.equals("he") && nameHe != null && !nameHe.isEmpty()) {
            return nameHe;
        }
        return nameEn;
    }
}
