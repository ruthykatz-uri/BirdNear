package com.yourname.birdnear.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.yourname.birdnear.data.SightingRepository;
import com.yourname.birdnear.data.local.SightingWithSpecies;

import java.util.List;

/**
 * Holds the data of the Sightings tab. Android destroys and rebuilds the screen when the phone is
 * turned sideways, but it keeps this object, so the list is not loaded again.
 */
public class SightingsViewModel extends AndroidViewModel {

    private final LiveData<List<SightingWithSpecies>> sightings;

    public SightingsViewModel(@NonNull Application application) {
        super(application);
        sightings = new SightingRepository(application).getMySightings();
    }

    public LiveData<List<SightingWithSpecies>> getSightings() {
        return sightings;
    }
}
