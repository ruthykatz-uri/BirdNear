package com.yourname.birdnear.ui;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.game.Find;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.LifeListEntry;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.ml.LocalBirds;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Holds the state of the game while a screen is turned. */
public class GameViewModel extends AndroidViewModel {

    private final LiveData<List<Find>> finds;
    private final MediatorLiveData<Game.State> state = new MediatorLiveData<>();
    private final LiveData<List<LifeListEntry>> collection;
    private final MutableLiveData<List<SpeciesEntity>> localBirds = new MutableLiveData<>();
    private final ExecutorService modelThread = Executors.newSingleThreadExecutor();
    /** For which place and day {@link #localBirds} was worked out. */
    private String localBirdsFor = "";

    public GameViewModel(@NonNull Application application) {
        super(application);
        AppDatabase database = AppDatabase.getInstance(application);
        finds = database.sightingDao().watchFinds();
        collection = database.sightingDao().watchLifeList();
        state.addSource(finds, this::play);
    }

    private void play(List<Find> finds) {
        state.setValue(Game.play(finds, LocalDate.now(), ZoneId.systemDefault()));
    }

    /** The screen came back. It may be another day by now, with other goals. */
    void refresh() {
        if (finds.getValue() != null) {
            play(finds.getValue());
        }
    }

    LiveData<Game.State> getState() {
        return state;
    }

    /** The birds the user has, the newest discovery first. */
    LiveData<List<LifeListEntry>> getCollection() {
        return collection;
    }

    /** The birds that usually live around the user now, the most common first. */
    LiveData<List<SpeciesEntity>> getLocalBirds() {
        return localBirds;
    }

    /** @return false if the user's place is not known */
    boolean findLocalBirds() {
        double[] place = new AppPreferences(getApplication()).getLastPlace();
        if (place == null) {
            return false;
        }
        LocalDate today = LocalDate.now();
        String wanted = Math.round(place[0] * 10) + "," + Math.round(place[1] * 10) + "," + today;
        if (!wanted.equals(localBirdsFor)) {
            localBirdsFor = wanted;
            modelThread.execute(() -> {
                try {
                    localBirds.postValue(
                            LocalBirds.find(getApplication(), place[0], place[1], today));
                } catch (IOException | RuntimeException e) {
                    Log.w("GameViewModel", "Could not work out the birds of this area", e);
                }
            });
        }
        return true;
    }

    @Override
    protected void onCleared() {
        modelThread.shutdown();
    }
}
