package com.yourname.birdnear.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;

/** The questions we can ask the species table. */
@Dao
public interface SpeciesDao {

    /** Adds a bird. If it is already in the table, nothing changes. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(SpeciesEntity species);
}
