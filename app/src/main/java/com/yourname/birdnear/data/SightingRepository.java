package com.yourname.birdnear.data;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SightingDao;
import com.yourname.birdnear.data.local.SightingWithSpecies;

import java.util.List;

/**
 * The one place screens ask for sightings. Today every answer comes from the phone's database. When
 * shared sightings arrive in week 4, the choice between phone and internet is made here, and the
 * screens don't have to change.
 */
public class SightingRepository {

    private final SightingDao sightingDao;

    public SightingRepository(Context context) {
        sightingDao = AppDatabase.getInstance(context).sightingDao();
    }

    /** The user's own sightings, newest first. */
    public LiveData<List<SightingWithSpecies>> getMySightings() {
        return sightingDao.watchAll();
    }
}
