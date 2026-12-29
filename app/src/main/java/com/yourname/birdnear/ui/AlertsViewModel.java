package com.yourname.birdnear.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.yourname.birdnear.data.local.AlertBird;
import com.yourname.birdnear.data.local.AppDatabase;

import java.util.List;

/** The birds of "My alerts". */
public class AlertsViewModel extends AndroidViewModel {

    public AlertsViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<List<AlertBird>> getBirds() {
        return AppDatabase.getInstance(getApplication()).alertBirdDao().watchAll();
    }
}
