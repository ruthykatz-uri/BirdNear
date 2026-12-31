package com.yourname.birdnear.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.location.Location;
import android.os.Looper;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SightingSource;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.ml.Guess;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(RobolectricTestRunner.class)
public class SightingRepositoryTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final SoundClips soundClips = new SoundClips(context);
    private final AppDatabase database =
            Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                    .allowMainThreadQueries()
                    .setQueryExecutor(Runnable::run)
                    .setTransactionExecutor(Runnable::run)
                    .build();
    private final SightingRepository repository = new SightingRepository(database, soundClips, new PhotoFiles(context));

    @After
    public void closeDatabase() {
        database.close();
    }

    @Test
    public void aSavedBirdIsInTheListWithItsSound() throws IOException {
        Location location = new Location("test");
        location.setLatitude(32.1);
        location.setLongitude(34.8);

        repository.saveHeardBird(hoopoe(), 1234, location);

        SightingWithSpecies saved = onlySighting();
        assertEquals("דוכיפת", saved.getBirdName("he"));
        assertEquals(SightingSource.SOUND, saved.sighting.source);
        assertEquals(0.9f, saved.sighting.confidence, 0);
        assertEquals(1234, saved.sighting.timestamp);
        assertEquals(32.1, saved.sighting.lat, 0);
        assertEquals(34.8, saved.sighting.lng, 0);

        byte[] file = Files.readAllBytes(soundClips.get(saved.sighting.id).toPath());
        ByteBuffer bytes = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(44 + 6, file.length);
        assertEquals(48_000, bytes.getInt(24));
        // A quiet sound is saved 8 times louder, see WavFile.
        assertEquals(-16, bytes.getShort(46));
    }

    @Test
    public void aBirdCanBeSavedWithoutAPlaceAndTwice() {
        repository.saveHeardBird(hoopoe(), 1, null);
        assertNull(onlySighting().sighting.lat);

        repository.saveHeardBird(hoopoe(), 2, null);
        assertEquals(2, sightings().size());
    }

    @Test
    public void aSavedBirdTellsWhatItBroughtInTheGame() {
        AtomicReference<Game.Reward> reward = new AtomicReference<>();
        repository.saveHeardBird(hoopoe(), 1, null, reward::set);
        assertTrue(reward.get().isNewKind());
        assertEquals(1, reward.get().after().kinds().size());

        repository.saveHeardBird(hoopoe(), 2, null, reward::set);
        assertFalse(reward.get().isNewKind());
        assertEquals(0, reward.get().points());
    }

    @Test
    public void aDeletedBirdTakesItsSoundWithIt() {
        repository.saveHeardBird(hoopoe(), 1, null);
        SightingWithSpecies saved = onlySighting();

        repository.delete(saved.sighting);

        assertEquals(0, sightings().size());
        assertFalse(soundClips.get(saved.sighting.id).exists());
    }

    private static Guess hoopoe() {
        SpeciesEntity species = new SpeciesEntity();
        species.speciesCode = "hoopoe";
        species.scientificName = "Upupa epops";
        species.nameEn = "Eurasian Hoopoe";
        species.nameHe = "דוכיפת";
        return new Guess(species, 0.9f, new short[] {1, -2, 3});
    }

    private SightingWithSpecies onlySighting() {
        assertEquals(1, sightings().size());
        return sightings().get(0);
    }

    private List<SightingWithSpecies> sightings() {
        AtomicReference<List<SightingWithSpecies>> value = new AtomicReference<>();
        repository.getMySightings().observeForever(value::set);
        shadowOf(Looper.getMainLooper()).idle();
        return value.get();
    }
}
