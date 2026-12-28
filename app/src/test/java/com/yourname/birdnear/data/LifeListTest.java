package com.yourname.birdnear.data;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.yourname.birdnear.data.badges.Badge;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.LifeListEntry;
import com.yourname.birdnear.data.local.SightingEntity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(RobolectricTestRunner.class)
public class LifeListTest {

    @Test
    public void eachSpeciesAppearsOnceWithItsFirstDate() {
        Context context = ApplicationProvider.getApplicationContext();
        AppDatabase database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries().setQueryExecutor(Runnable::run)
                .setTransactionExecutor(Runnable::run).build();
        add(database, "a", "hoopoe", 50);
        add(database, "b", "hoopoe", 10);
        add(database, "c", "eurrob1", 30);

        AtomicReference<List<LifeListEntry>> list = new AtomicReference<>();
        database.sightingDao().watchLifeList().observeForever(list::set);
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals(2, list.get().size());
        assertEquals("eurrob1", list.get().get(0).speciesCode);
        assertEquals(10, list.get().get(1).firstSeen);
        assertEquals(2, list.get().get(1).times);
        database.close();
    }

    @Test
    public void badgesAreEarnedByTheNumberOfSpecies() {
        assertEquals(List.of(), Badge.earned(0));
        assertEquals(List.of(Badge.FIRST_BIRD), Badge.earned(4));
        assertEquals(List.of(Badge.FIRST_BIRD, Badge.FIVE_SPECIES, Badge.TEN_SPECIES),
                Badge.earned(10));
    }

    private static void add(AppDatabase database, String id, String code, long time) {
        SightingEntity sighting = new SightingEntity();
        sighting.id = id;
        sighting.speciesCode = code;
        sighting.scientificName = code;
        sighting.timestamp = time;
        database.sightingDao().insert(sighting);
    }
}
