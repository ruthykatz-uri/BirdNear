package com.yourname.birdnear.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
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
        SampleData.insertInto(database);

        List<SightingWithSpecies> sightings = currentValue(database.sightingDao().watchAll());

        assertEquals(10, sightings.size());
        for (int i = 1; i < sightings.size(); i++) {
            assertTrue(sightings.get(i - 1).sighting.timestamp > sightings.get(i).sighting.timestamp);
        }
    }

    @Test
    public void everySampleSightingFindsItsBird() {
        SampleData.insertInto(database);

        for (SightingWithSpecies item : currentValue(database.sightingDao().watchAll())) {
            assertNotNull(item.sighting.speciesCode, item.species);
            assertEquals(item.species.scientificName, item.sighting.scientificName);
        }
    }

    @Test
    public void unknownBirdIsShownByItsScientificName() {
        SightingEntity sighting = new SightingEntity();
        sighting.id = "1";
        sighting.speciesCode = "not-in-the-species-table";
        sighting.scientificName = "Upupa epops";
        database.sightingDao().insertAll(List.of(sighting));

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

    private static <T> T currentValue(LiveData<T> liveData) {
        AtomicReference<T> value = new AtomicReference<>();
        liveData.observeForever(value::set);
        shadowOf(Looper.getMainLooper()).idle();
        return value.get();
    }
}
