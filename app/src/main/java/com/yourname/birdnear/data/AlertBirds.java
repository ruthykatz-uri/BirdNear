package com.yourname.birdnear.data;

import android.content.Context;
import android.util.Log;

import androidx.annotation.Nullable;

import com.yourname.birdnear.data.local.AlertBird;
import com.yourname.birdnear.data.local.AlertBirdDao;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SpeciesEntity;

import java.io.IOException;

/** Writes the list "My alerts". Every method waits for the database: use a background thread. */
public final class AlertBirds {

    private AlertBirds() {
    }

    /**
     * Puts a bird in the list, or updates where it was last reported.
     *
     * @param name   used only if the bird is not in the app's own list of species
     * @param lat    or null if the report has no place
     * @param seenAt when the bird was reported, or 0 if that is not known
     */
    public static void record(Context context, String speciesCode, String name,
            @Nullable Double lat, @Nullable Double lng, long seenAt) {
        SpeciesEntity species = null;
        try {
            species = new SpeciesRepository(context).getSaved(speciesCode);
        } catch (IOException e) {
            Log.w("AlertBirds", "Could not read the list of birds", e);
        }
        AlertBirdDao dao = AppDatabase.getInstance(context).alertBirdDao();
        AlertBird bird = dao.find(speciesCode);
        if (bird == null) {
            bird = new AlertBird();
            bird.speciesCode = speciesCode;
        }
        bird.nameEn = species != null ? species.nameEn : name;
        bird.nameHe = species != null ? species.nameHe : bird.nameHe;
        bird.addedAt = System.currentTimeMillis();
        moveTo(bird, lat, lng, seenAt);
        dao.save(bird);
    }

    /** Remembers a newer report of a bird that is already in the list. Others are ignored. */
    public static void spotted(Context context, String speciesCode, double lat, double lng,
            long seenAt) {
        AlertBirdDao dao = AppDatabase.getInstance(context).alertBirdDao();
        AlertBird bird = dao.find(speciesCode);
        if (bird != null && moveTo(bird, lat, lng, seenAt)) {
            dao.save(bird);
        }
    }

    /** An older report never replaces a newer place. */
    static boolean moveTo(AlertBird bird, @Nullable Double lat, @Nullable Double lng, long seenAt) {
        if (lat == null || lng == null || bird.lat != null && seenAt < bird.seenAt) {
            return false;
        }
        bird.lat = lat;
        bird.lng = lng;
        bird.seenAt = seenAt;
        return true;
    }
}
