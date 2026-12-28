package com.yourname.birdnear.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

/**
 * The questions we can ask the sightings table. DAO means "data access object".
 *
 * <p>This is an interface: it only says which methods exist. Room writes the code inside them when
 * the app is built, and it checks the SQL then too, so a typo in a query fails the build instead of
 * crashing the app.
 */
@Dao
public interface SightingDao {

    /**
     * All sightings, newest first. LiveData is a value that can be watched: whenever the table
     * changes, whoever is watching gets the new list.
     */
    @Transaction
    @Query("SELECT * FROM sightings ORDER BY timestamp DESC")
    LiveData<List<SightingWithSpecies>> watchAll();

    @Insert
    void insertAll(List<SightingEntity> sightings);
}
