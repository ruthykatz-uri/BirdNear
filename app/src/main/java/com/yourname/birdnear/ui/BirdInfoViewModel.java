package com.yourname.birdnear.ui;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.yourname.birdnear.data.AlertBirds;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.BirdFacts;
import com.yourname.birdnear.data.SpeciesRepository;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SpeciesEntity;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loads one bird: first what the phone knows, then what Wikipedia says. */
public class BirdInfoViewModel extends AndroidViewModel {

    /**
     * @param bird    the bird, or null if the code is unknown
     * @param loading true while Wikipedia is being asked
     * @param offline true if Wikipedia could not be reached
     */
    record Page(SpeciesEntity bird, boolean loading, boolean offline) {
    }

    private final MutableLiveData<Page> page = new MutableLiveData<>();
    private final MutableLiveData<BirdFacts> facts = new MutableLiveData<>();
    private final ExecutorService thread = Executors.newSingleThreadExecutor();
    private final SpeciesRepository repository;
    private String speciesCode;

    public BirdInfoViewModel(@NonNull Application application) {
        super(application);
        repository = new SpeciesRepository(application);
    }

    LiveData<Page> getPage() {
        return page;
    }

    /** What the bird eats and how it travels. Needs {@link #loadFacts}. */
    LiveData<BirdFacts> getFacts() {
        return facts;
    }

    /** Reads the facts of a bird from the app's own lists. They don't need the internet. */
    void loadFacts(String code) {
        if (facts.getValue() != null) {
            return;
        }
        thread.execute(() -> {
            try {
                BirdFacts found = BirdFacts.find(getApplication(), code,
                        new AppPreferences(getApplication()).getLastPlace());
                if (found != null) {
                    facts.postValue(found);
                }
            } catch (IOException e) {
                Log.e("BirdInfoViewModel", "Could not read the facts about birds", e);
            }
        });
    }

    LiveData<Integer> getSightingCount(String speciesCode) {
        return AppDatabase.getInstance(getApplication()).sightingDao().watchCount(speciesCode);
    }

    LiveData<Boolean> isInAlerts(String speciesCode) {
        return AppDatabase.getInstance(getApplication()).alertBirdDao().watchContains(speciesCode);
    }

    /** Adds the bird to "My alerts", or takes it out. */
    void setInAlerts(SpeciesEntity bird, boolean on) {
        thread.execute(() -> {
            if (on) {
                AlertBirds.record(getApplication(), bird.speciesCode, bird.nameEn, null, null, 0);
            } else {
                AppDatabase.getInstance(getApplication()).alertBirdDao().remove(bird.speciesCode);
            }
        });
    }

    /** Starts loading. Calling it again, for example after turning the phone, does nothing. */
    void load(String code) {
        if (code.equals(speciesCode)) {
            return;
        }
        speciesCode = code;
        fetch(code);
    }

    /** Asks Wikipedia again, after it could not be reached. */
    void retry() {
        if (speciesCode != null) {
            fetch(speciesCode);
        }
    }

    private void fetch(String code) {
        thread.execute(() -> {
            try {
                SpeciesEntity bird = repository.getSaved(code);
                if (bird == null || !repository.needsFetching(bird)) {
                    page.postValue(new Page(bird, false, false));
                    return;
                }
                page.postValue(new Page(bird, true, false));
                try {
                    page.postValue(new Page(repository.fetch(bird), false, false));
                } catch (IOException e) {
                    Log.i("BirdInfoViewModel", "Wikipedia is not reachable", e);
                    page.postValue(new Page(bird, false, true));
                }
            } catch (IOException e) {
                Log.e("BirdInfoViewModel", "Could not read the list of birds", e);
            }
        });
    }

    @Override
    protected void onCleared() {
        thread.shutdown();
    }
}
