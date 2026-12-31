package com.yourname.birdnear.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.LifeListEntry;
import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.local.SightingSource;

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
    public void aCardShowsTheNewestPhoto() {
        Context context = ApplicationProvider.getApplicationContext();
        AppDatabase database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries().setQueryExecutor(Runnable::run)
                .setTransactionExecutor(Runnable::run).build();
        add(database, "a", "hoopoe", 10, SightingSource.PHOTO);
        add(database, "b", "hoopoe", 20, SightingSource.PHOTO);
        add(database, "c", "hoopoe", 30, SightingSource.SOUND);
        add(database, "d", "eurrob1", 40, SightingSource.SOUND);

        AtomicReference<List<LifeListEntry>> list = new AtomicReference<>();
        database.sightingDao().watchLifeList().observeForever(list::set);
        shadowOf(Looper.getMainLooper()).idle();

        assertNull(list.get().get(0).photoId);
        assertEquals("b", list.get().get(1).photoId);
        database.close();
    }

    private static void add(AppDatabase database, String id, String code, long time) {
        add(database, id, code, time, SightingSource.SOUND);
    }

    private static void add(AppDatabase database, String id, String code, long time,
            SightingSource source) {
        SightingEntity sighting = new SightingEntity();
        sighting.id = id;
        sighting.speciesCode = code;
        sighting.scientificName = code;
        sighting.timestamp = time;
        sighting.source = source;
        database.sightingDao().insert(sighting);
    }
}
