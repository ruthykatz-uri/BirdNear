package com.yourname.birdnear.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.data.remote.SharedSightings;

import java.util.List;

/** The sightings of all users, for the list and the map. */
public class SharedViewModel extends ViewModel {

    private final LiveData<List<SharedSighting>> newest = Cloud.isConfigured()
            ? SharedSightings.watchNewest() : new MutableLiveData<>(List.of());

    LiveData<List<SharedSighting>> getNewest() {
        return newest;
    }
}
