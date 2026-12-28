package com.yourname.birdnear.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.LifeListEntry;

import java.util.List;

/** Holds the life list while the screen is turned. */
public class LifeListViewModel extends AndroidViewModel {

    private final LiveData<List<LifeListEntry>> species;

    public LifeListViewModel(@NonNull Application application) {
        super(application);
        species = AppDatabase.getInstance(application).sightingDao().watchLifeList();
    }

    LiveData<List<LifeListEntry>> getSpecies() {
        return species;
    }
}
