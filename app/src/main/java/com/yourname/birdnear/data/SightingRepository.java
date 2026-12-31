package com.yourname.birdnear.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.location.Location;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.yourname.birdnear.background.ShareWorker;
import com.yourname.birdnear.data.game.Find;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.local.SightingSource;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSightings;
import com.yourname.birdnear.ml.Guess;

import java.io.IOException;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The one place screens ask for sightings. Today every answer comes from the phone's database. When
 * shared sightings arrive in week 4, the choice between phone and internet is made here, and the
 * screens don't have to change.
 */
public class SightingRepository {

    private final AppDatabase database;
    private final SoundClips soundClips;
    private final PhotoFiles photoFiles;
    /** What happens after a sighting is saved: it may be shared. */
    private Consumer<String> afterSave = sightingId -> { };

    public SightingRepository(Context context) {
        this(AppDatabase.getInstance(context), new SoundClips(context), new PhotoFiles(context));
        Context app = context.getApplicationContext();
        afterSave = sightingId -> {
            if (new AppPreferences(app).isSharing() && Cloud.isConfigured()) {
                ShareWorker.share(app, sightingId);
            }
        };
    }

    /** For tests, which bring their own database. */
    SightingRepository(AppDatabase database, SoundClips soundClips, PhotoFiles photoFiles) {
        this.database = database;
        this.soundClips = soundClips;
        this.photoFiles = photoFiles;
    }

    /** The user's own sightings, newest first. */
    public LiveData<List<SightingWithSpecies>> getMySightings() {
        return database.sightingDao().watchAll();
    }

    /**
     * Saves a bird that was heard, with its sound. The work happens in the background, and the list
     * updates by itself when it is done.
     *
     * @param heardAt  milliseconds since 1970
     * @param location where it was heard, or null if that is not known
     * @param saved    gets what the bird brought in the game, on a background thread
     */
    public void saveHeardBird(Guess guess, long heardAt, @Nullable Location location,
            Consumer<Game.Reward> saved) {
        SightingEntity sighting = newSighting(guess, SightingSource.SOUND, heardAt, location);
        save(sighting, guess.species(), () -> soundClips.save(sighting.id, guess.sound()), saved);
    }

    public void saveHeardBird(Guess guess, long heardAt, @Nullable Location location) {
        saveHeardBird(guess, heardAt, location, reward -> { });
    }

    /** The same for a bird that was photographed. */
    public void savePhotographedBird(Guess guess, Bitmap photo, long takenAt,
            @Nullable Location location, Consumer<Game.Reward> saved) {
        SightingEntity sighting = newSighting(guess, SightingSource.PHOTO, takenAt, location);
        save(sighting, guess.species(), () -> photoFiles.save(sighting.id, photo), saved);
    }

    /** Removes a sighting with its sound and photo, and the post that the others see. */
    public void delete(SightingEntity sighting) {
        database.getTransactionExecutor().execute(() -> {
            database.sightingDao().delete(sighting.id);
            soundClips.get(sighting.id).delete();
            photoFiles.get(sighting.id).delete();
            if (sighting.isPublic && Account.user() != null) {
                SharedSightings.delete(sighting.id);
            }
        });
    }

    private static SightingEntity newSighting(Guess guess, SightingSource source, long time,
            @Nullable Location location) {
        SightingEntity sighting = new SightingEntity();
        sighting.id = UUID.randomUUID().toString(); // A long random text that never repeats
        sighting.speciesCode = guess.species().speciesCode;
        sighting.scientificName = guess.species().scientificName;
        sighting.confidence = guess.confidence();
        sighting.source = source;
        sighting.timestamp = time;
        if (location != null) {
            sighting.lat = location.getLatitude();
            sighting.lng = location.getLongitude();
        }
        return sighting;
    }

    /** Writing a file, which can fail. */
    private interface FileWriting {
        void write() throws IOException;
    }

    private void save(SightingEntity sighting, SpeciesEntity species, FileWriting file,
            Consumer<Game.Reward> saved) {
        database.getTransactionExecutor().execute(() -> {
            try {
                file.write();
            } catch (IOException e) {
                // For example, the phone is full. The sighting is worth keeping without its file.
                Log.w("SightingRepository", "Could not save the file of a sighting", e);
            }
            List<Find> before = database.sightingDao().finds();
            // A transaction saves both rows or none, so a sighting never misses its bird.
            database.runInTransaction(() -> {
                database.speciesDao().insert(species);
                database.sightingDao().insert(sighting);
            });
            afterSave.accept(sighting.id);
            saved.accept(Game.reward(before, find(sighting), ZoneId.systemDefault()));
        });
    }

    private static Find find(SightingEntity sighting) {
        Find find = new Find();
        find.speciesCode = sighting.speciesCode;
        find.timestamp = sighting.timestamp;
        find.lat = sighting.lat;
        find.lng = sighting.lng;
        find.source = sighting.source;
        return find;
    }
}
