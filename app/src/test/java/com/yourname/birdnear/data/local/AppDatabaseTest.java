package com.yourname.birdnear.data.local;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Robolectric runs these tests on the computer, without a phone. */
@RunWith(RobolectricTestRunner.class)
public class AppDatabaseTest {

    private AppDatabase database;

    @Before
    public void openEmptyDatabase() {
        // In memory, so every test starts clean. "Runnable::run" makes the work happen right away
        // instead of on a background thread, so the test does not have to wait.
        database = Room.inMemoryDatabaseBuilder(
                        ApplicationProvider.getApplicationContext(), AppDatabase.class)
                .allowMainThreadQueries()
                .setQueryExecutor(Runnable::run)
                .setTransactionExecutor(Runnable::run)
                .build();
    }

    @After
    public void closeDatabase() {
        database.close();
    }

    @Test
    public void sightingsComeNewestFirst() {
        for (long time : new long[] {2, 3, 1}) {
            SightingEntity sighting = new SightingEntity();
            sighting.id = "sighting " + time;
            sighting.timestamp = time;
            database.sightingDao().insert(sighting);
        }

        List<SightingWithSpecies> sightings = currentValue(database.sightingDao().watchAll());

        assertEquals(3, sightings.get(0).sighting.timestamp);
        assertEquals(1, sightings.get(2).sighting.timestamp);
    }

    @Test
    public void unknownBirdIsShownByItsScientificName() {
        SightingEntity sighting = new SightingEntity();
        sighting.id = "1";
        sighting.speciesCode = "not-in-the-species-table";
        sighting.scientificName = "Upupa epops";
        database.sightingDao().insert(sighting);

        SightingWithSpecies saved = currentValue(database.sightingDao().watchAll()).get(0);

        assertEquals("Upupa epops", saved.getBirdName("en"));
    }

    @Test
    public void birdWithoutHebrewNameIsShownInEnglish() {
        SpeciesEntity species = new SpeciesEntity();
        species.nameEn = "Laughing Dove";
        assertEquals("Laughing Dove", species.getName("he"));

        species.nameHe = "צוצלת";
        assertEquals("צוצלת", species.getName("he"));
        assertEquals("Laughing Dove", species.getName("en"));
    }

    /** The app may learn the Hebrew name from Wikipedia only after the bird is followed. */
    @Test
    public void followedBirdGetsTheHebrewNameThatWasLearnedLater() {
        AlertBird followed = new AlertBird();
        followed.speciesCode = "bkcchi";
        followed.nameEn = "Black-capped Chickadee";
        database.alertBirdDao().save(followed);
        assertEquals("Black-capped Chickadee", nameOfFollowedBird("he"));

        SpeciesEntity species = new SpeciesEntity();
        species.speciesCode = "bkcchi";
        species.nameEn = "Black-capped Chickadee";
        database.speciesDao().insert(species);
        assertEquals("Black-capped Chickadee", nameOfFollowedBird("he"));

        species.nameHe = "ירגזי שחור-כיפה";
        database.speciesDao().update(species);
        assertEquals("ירגזי שחור-כיפה", nameOfFollowedBird("he"));
        assertEquals("Black-capped Chickadee", nameOfFollowedBird("en"));
    }

    private String nameOfFollowedBird(String language) {
        return currentValue(database.alertBirdDao().watchAll()).get(0).getName(language);
    }

    private static <T> T currentValue(LiveData<T> liveData) {
        AtomicReference<T> value = new AtomicReference<>();
        liveData.observeForever(value::set);
        shadowOf(Looper.getMainLooper()).idle();
        return value.get();
    }
}
