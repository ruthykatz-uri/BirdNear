package com.yourname.birdnear.data;

import android.content.Context;
import android.util.Log;

import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.data.remote.WikipediaClient;
import com.yourname.birdnear.ml.SpeciesList;

import java.io.IOException;

/**
 * The one place screens ask about a bird. What Wikipedia said is kept in the database, so a bird's
 * page works without internet after it was opened once.
 */
public class SpeciesRepository {

    private static final long MONTH = 30L * 24 * 60 * 60 * 1000;

    private final Context context;
    private final AppDatabase database;
    private final WikipediaClient wikipedia;

    public SpeciesRepository(Context context) {
        this(context, AppDatabase.getInstance(context), new WikipediaClient());
    }

    SpeciesRepository(Context context, AppDatabase database, WikipediaClient wikipedia) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.wikipedia = wikipedia;
    }

    /** What the phone already knows, or null for an unknown code. Call on a background thread. */
    public SpeciesEntity getSaved(String speciesCode) throws IOException {
        SpeciesEntity saved = database.speciesDao().find(speciesCode);
        if (saved != null) {
            return saved;
        }
        SpeciesList species = new SpeciesList(context);
        for (int i = 0; i < species.size(); i++) {
            SpeciesEntity bird = species.getBird(i);
            if (bird != null && bird.speciesCode.equals(speciesCode)) {
                return bird;
            }
        }
        return null;
    }

    public boolean needsFetching(SpeciesEntity bird) {
        return System.currentTimeMillis() - bird.infoFetchedAt > MONTH;
    }

    /** Asks Wikipedia and saves the answer. Call on a background thread. */
    public SpeciesEntity fetch(SpeciesEntity bird) throws IOException {
        WikipediaClient.BirdPage page = wikipedia.find(bird.scientificName);
        if (page != null) {
            bird.description = page.textEn;
            // A part that failed this time does not erase what was saved before.
            if (!page.partial || page.textHe != null) {
                bird.descriptionHe = page.textHe;
            }
            if (!page.partial || page.imageUrl != null) {
                bird.imageUrl = page.imageUrl;
                bird.imageCredit = page.imageCredit;
            }
            if (!page.partial || page.soundUrl != null) {
                bird.soundUrl = page.soundUrl;
                bird.soundCredit = page.soundCredit;
            }
            if (bird.nameHe == null && page.nameHe != null) {
                // Wikipedia adds "(bird)" to some titles, which is not part of the name.
                bird.nameHe = page.nameHe.replaceAll("\\s*\\(.*\\)", "");
            }
        }
        // An incomplete page is asked for again the next time it is opened.
        bird.infoFetchedAt = page != null && page.partial ? 0 : System.currentTimeMillis();
        try {
            database.runInTransaction(() -> {
                database.speciesDao().insert(bird);
                database.speciesDao().update(bird);
            });
        } catch (RuntimeException e) {
            Log.w("SpeciesRepository", "Could not save the bird", e);
        }
        return bird;
    }
}
