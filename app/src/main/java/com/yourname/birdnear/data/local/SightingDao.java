package com.yourname.birdnear.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import com.yourname.birdnear.data.game.Find;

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
    void insert(SightingEntity sighting);

    @Query("SELECT * FROM sightings WHERE id = :id")
    SightingEntity find(String id);

    @Query("DELETE FROM sightings WHERE id = :id")
    void delete(String id);

    /** Remembers that the others can see this sighting. */
    @Query("UPDATE sightings SET isPublic = 1 WHERE id = :id")
    void markPublic(String id);

    /** How many times the user saved this bird. */
    @Query("SELECT COUNT(*) FROM sightings WHERE speciesCode = :speciesCode")
    LiveData<Integer> watchCount(String speciesCode);

    /** Every species the user ever saved, the newest discovery first. */
    @Query("SELECT s.speciesCode AS speciesCode, s.scientificName AS scientificName,"
            + " p.nameEn AS nameEn, p.nameHe AS nameHe, p.imageUrl AS imageUrl,"
            + " (SELECT id FROM sightings x WHERE x.speciesCode = s.speciesCode"
            + " AND x.source = 'PHOTO' ORDER BY x.timestamp DESC LIMIT 1) AS photoId,"
            + " MIN(s.timestamp) AS firstSeen, COUNT(*) AS times"
            + " FROM sightings s LEFT JOIN species p ON p.speciesCode = s.speciesCode"
            + " GROUP BY s.speciesCode ORDER BY firstSeen DESC")
    LiveData<List<LifeListEntry>> watchLifeList();

    /** What the game counts. */
    @Query("SELECT speciesCode, timestamp, lat, lng, source FROM sightings")
    LiveData<List<Find>> watchFinds();

    @Query("SELECT speciesCode, timestamp, lat, lng, source FROM sightings")
    List<Find> finds();
}
