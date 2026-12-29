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

    @Query("SELECT * FROM alert_birds ORDER BY addedAt DESC")
    LiveData<List<AlertBird>> watchAll();

    @Query("SELECT COUNT(*) > 0 FROM alert_birds WHERE speciesCode = :speciesCode")
    LiveData<Boolean> watchContains(String speciesCode);

    @Query("SELECT speciesCode FROM alert_birds")
    List<String> codes();

    @Query("DELETE FROM alert_birds WHERE speciesCode = :speciesCode")
    void remove(String speciesCode);
}
