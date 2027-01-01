package com.yourname.birdnear.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

/** The questions we can ask the table of "My alerts". */
@Dao
public interface AlertBirdDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(AlertBird bird);

    @Query("SELECT * FROM alert_birds WHERE speciesCode = :speciesCode")
    AlertBird find(String speciesCode);

    /** The Hebrew name may have been learned from Wikipedia after the bird got into this list. */
    @Query("SELECT a.speciesCode, a.nameEn, COALESCE(p.nameHe, a.nameHe) AS nameHe, a.lat, a.lng,"
            + " a.seenAt, a.addedAt FROM alert_birds a"
            + " LEFT JOIN species p ON p.speciesCode = a.speciesCode ORDER BY a.addedAt DESC")
    LiveData<List<AlertBird>> watchAll();

    @Query("SELECT COUNT(*) > 0 FROM alert_birds WHERE speciesCode = :speciesCode")
    LiveData<Boolean> watchContains(String speciesCode);

    @Query("SELECT speciesCode FROM alert_birds")
    List<String> codes();

    @Query("DELETE FROM alert_birds WHERE speciesCode = :speciesCode")
    void remove(String speciesCode);
}
