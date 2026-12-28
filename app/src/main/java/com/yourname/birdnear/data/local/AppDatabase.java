package com.yourname.birdnear.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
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
@Database(entities = {SightingEntity.class, SpeciesEntity.class}, version = 1)
public abstract class AppDatabase extends RoomDatabase {

    /** "static" means there is one copy for the whole app, not one per object. */
    private static AppDatabase instance;

    public abstract SightingDao sightingDao();

    public abstract SpeciesDao speciesDao();

    /**
     * Returns the database, opening it on the first call. Everyone shares the same object, because
     * two open copies would not notice each other's changes. "synchronized" lets only one thread in
     * at a time, so two callers can't both create it.
     */
    public static synchronized AppDatabase getInstance(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(
                            context.getApplicationContext(), AppDatabase.class, "birdnear.db")
                    .addCallback(new AddSampleData())
                    .build();
        }
        return instance;
    }

    /** Fills the new, empty database with made-up sightings. Remove this in week 2. */
    private static class AddSampleData extends RoomDatabase.Callback {
        @Override
        public void onCreate(@NonNull SupportSQLiteDatabase db) {
            // Room calls this once, when the database file is created. Writing to a database is slow
            // work, so it runs on Room's background thread and never freezes the screen.
            instance.getTransactionExecutor().execute(() -> SampleData.insertInto(instance));
        }
    }
}
