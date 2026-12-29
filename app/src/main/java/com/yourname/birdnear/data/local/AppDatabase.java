package com.yourname.birdnear.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.AutoMigration;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * The app's database, stored in one file on the phone.
 *
 * <p>When a table changes, raise {@code version} and add a migration, so that people who already use
 * the app keep their sightings.
 */
@Database(
        // Room writes the code that adds the new columns by itself, so no saved data is lost.
        autoMigrations = {@AutoMigration(from = 1, to = 2), @AutoMigration(from = 2, to = 3)},
        entities = {SightingEntity.class, SpeciesEntity.class, AlertBird.class}, version = 3)
public abstract class AppDatabase extends RoomDatabase {

    /** "static" means there is one copy for the whole app, not one per object. */
    private static AppDatabase instance;

    public abstract SightingDao sightingDao();

    public abstract SpeciesDao speciesDao();

    public abstract AlertBirdDao alertBirdDao();

    /**
     * Returns the database, opening it on the first call. Everyone shares the same object, because
     * two open copies would not notice each other's changes. "synchronized" lets only one thread in
     * at a time, so two callers can't both create it.
     */
    public static synchronized AppDatabase getInstance(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(
                            context.getApplicationContext(), AppDatabase.class, "birdnear.db")
                    .addCallback(new RemoveSampleData())
                    .build();
        }
        return instance;
    }

    /** Deletes the made-up sightings that step 1 of the project put in the list. */
    private static class RemoveSampleData extends RoomDatabase.Callback {
        @Override
        public void onOpen(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("DELETE FROM sightings WHERE id LIKE 'sample-%'");
        }
    }
}
