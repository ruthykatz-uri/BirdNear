package com.yourname.birdnear.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

/** The questions we can ask the species table. */
@Dao
public interface SpeciesDao {

    /** Adds a bird. If it is already in the table, nothing changes. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(SpeciesEntity species);

    @Query("SELECT * FROM species WHERE speciesCode = :speciesCode")
    SpeciesEntity find(String speciesCode);

    /** Replaces a row with a newer version of it. */
    @Update
    void update(SpeciesEntity species);
}
