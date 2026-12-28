package com.yourname.birdnear.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;

import java.util.List;

/** The questions we can ask the species table. */
@Dao
public interface SpeciesDao {

    /** Adds birds. A bird that is already in the table is replaced by the new version. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<SpeciesEntity> species);
}
