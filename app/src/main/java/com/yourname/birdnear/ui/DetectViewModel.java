package com.yourname.birdnear.ui;

import android.Manifest;
import android.app.Application;
import android.graphics.Bitmap;
import android.location.Location;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresPermission;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.yourname.birdnear.background.ListeningService;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.LocationFinder;
import com.yourname.birdnear.data.SightingRepository;
import com.yourname.birdnear.data.game.Game;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.ml.AudioClassifier;
import com.yourname.birdnear.ml.AudioRecorder;
import com.yourname.birdnear.ml.Guess;
import com.yourname.birdnear.ml.GuessCollector;
import com.yourname.birdnear.ml.ImageClassifier;
import com.yourname.birdnear.ml.LocationFilter;
import com.yourname.birdnear.ml.SpeciesList;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Runs a listening session or identifies a photo, and keeps the result. The Detect, Camera and
 * Result screens share one copy.
 *
 * <p>A thread is a worker that runs code by itself. The screen has its own thread, and it freezes if
 * slow work runs there. So one extra thread records, and another one identifies. They are separate
 * because the recording must not wait while the model is thinking.
 */
public class DetectViewModel extends AndroidViewModel {

    /** What the Detect screen should show. */
    enum State { READY, LISTENING, IDENTIFYING, FOUND, NOTHING_FOUND, FAILED }

    /** After 10 windows, which is 30 seconds, it stops anyway. */
    private static final int MAX_WINDOWS = 10;

    private static final int GUESSES_TO_SHOW = 3;

    /** A bird that was saved, and what it brought in the game. */
    record Saved(SpeciesEntity bird, Game.Reward reward) {
    }

    /** An older place is not saved with a bird: the user may have moved since. */
    private static final long OLDEST_PLACE_NANOS = TimeUnit.MINUTES.toNanos(10);

    private final MutableLiveData<State> state = new MutableLiveData<>(State.READY);
    private final MutableLiveData<Float> level = new MutableLiveData<>(0f);
    private final MutableLiveData<Saved> saved = new MutableLiveData<>();

    private final ExecutorService recordingThread = Executors.newSingleThreadExecutor();
    private final ExecutorService modelThread = Executors.newSingleThreadExecutor();
    private final ExecutorService onlineThread = Executors.newSingleThreadExecutor();

    private final LocationFinder locationFinder;
    private final SightingRepository repository;

    // Opened when they are first needed, and used only on the model thread.
    private SpeciesList species;
    private AudioClassifier classifier;
    private LocationFilter locationFilter;
    private ImageClassifier imageClassifier;

    @Nullable
    private volatile Location location;
    @Nullable
    private volatile Detection detection;
    @Nullable
    private Session session;
    /** Counts what the user asked for. A late answer to an older question is ignored. */
    private final AtomicInteger request = new AtomicInteger();

    /** One press on the Listen button. */
    private static class Session {
        final AudioRecorder recorder = new AudioRecorder();
        final long startedAt = System.currentTimeMillis();
        GuessCollector collector;
        volatile boolean cancelled;
    }

    public DetectViewModel(@NonNull Application application) {
        super(application);
        locationFinder = new LocationFinder(application);
        repository = new SightingRepository(application);
    }

    LiveData<State> getState() {
        return state;
    }

    /** How loud it is, from 0 to 1. */
    LiveData<Float> getLevel() {
        return level;
    }

    /** The last result, or null if there is none. */
    @Nullable
    Detection getDetection() {
        return detection;
    }

    /** Looks for the phone's place ahead of time, so it is known by the time a bird is found. */
    void findLocation() {
        locationFinder.find(found -> location = found);
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    void startListening() {
        if (state.getValue() == State.LISTENING) {
            return;
        }
        request.incrementAndGet();
        findLocation();
        Session session = new Session();
        this.session = session;
        state.setValue(State.LISTENING);
        ListeningService.setMicrophoneBusy(true);
        recordingThread.execute(() -> {
            try {
                record(session);
            } finally {
                ListeningService.setMicrophoneBusy(false);
            }
        });
    }

    /**
     * Names the bird in a photo. The answer arrives through {@link #getState}, like after listening.
     *
     * @param takenNow false for a picture from the gallery: it may be from another place, so the
     *                 place of the phone says nothing about it
     */
    void identifyPhoto(PhotoSource source, boolean takenNow) {
        cancelListening();
        int asked = request.incrementAndGet();
        state.setValue(State.IDENTIFYING);
        modelThread.execute(() -> {
            try {
                Bitmap photo = source.read();
                openModels();
                if (imageClassifier == null) {
                    imageClassifier = new ImageClassifier(getApplication());
                }
                GuessCollector collector = new GuessCollector(species);
                collector.add(imageClassifier.classify(photo, species.size()), null);
                Location place = takenNow ? location : null;
                List<Guess> guesses = collector.best(GUESSES_TO_SHOW, weights(place));
                answer(asked, guesses.isEmpty() ? null : new Detection(guesses,
                        System.currentTimeMillis(), recent(place), photo, false));
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                // Besides a broken file: a picture the app may no longer read, or a huge one.
                Log.e("DetectViewModel", "Could not identify the photo", e);
                fail(asked);
            }
        });
    }

    /**
     * Asks the online AI about the sound or photo of the current result. Its answer replaces the
     * guesses, and arrives through {@link #getState} like any other result.
     */
    void askOnline() {
        Detection current = detection;
        if (current == null || state.getValue() == State.IDENTIFYING) {
            return;
        }
        int asked = request.incrementAndGet();
        state.setValue(State.IDENTIFYING);
        onlineThread.execute(() -> {
            try {
                List<Guess> guesses = OnlineIdentifier.identify(getApplication(), current);
                answer(asked, guesses.isEmpty() ? null : new Detection(guesses, current.time(),
                        current.location(), current.photo(), true));
            } catch (IOException | ExecutionException e) {
                Log.w("DetectViewModel", "Could not ask online", e);
                fail(asked);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    /** Shows the answer to a question, unless the user went on to something else meanwhile. */
    private void answer(int asked, @Nullable Detection found) {
        if (asked != request.get()) {
            return;
        }
        if (found != null) {
            detection = found;
        }
        state.postValue(found == null ? State.NOTHING_FOUND : State.FOUND);
    }

    private void fail(int asked) {
        if (asked == request.get()) {
            state.postValue(State.FAILED);
        }
    }

    /** The place, or null if it was found too long ago. */
    @Nullable
    private static Location recent(@Nullable Location place) {
        return place == null || SystemClock.elapsedRealtimeNanos()
                - place.getElapsedRealtimeNanos() > OLDEST_PLACE_NANOS ? null : place;
    }

    /** A way to get a picture, which runs on a background thread. */
    interface PhotoSource {
        Bitmap read() throws IOException;
    }

    /** Stops, and shows the best guesses so far. */
    void stopListening() {
        if (session != null) {
            session.recorder.stop();
        }
    }

    /** Stops without a result, for example when the user leaves the screen. */
    void cancelListening() {
        if (session != null) {
            session.cancelled = true;
            session.recorder.stop();
            session = null;
        }
        if (state.getValue() == State.LISTENING) {
            state.setValue(State.READY);
        }
    }

    /** The screen calls this after it reacted to FOUND, NOTHING_FOUND or FAILED. */
    void resultWasShown() {
        state.setValue(State.READY);
    }

    void save(Guess guess) {
        Detection detection = this.detection;
        if (detection != null) {
            Consumer<Game.Reward> done =
                    reward -> saved.postValue(new Saved(guess.species(), reward));
            if (detection.photo() == null) {
                repository.saveHeardBird(guess, detection.time(), detection.location(), done);
            } else {
                repository.savePhotographedBird(guess, detection.photo(), detection.time(),
                        detection.location(), done);
            }
        }
    }

    /** The bird that was just saved, until the screen has told the user about it. */
    LiveData<Saved> getSaved() {
        return saved;
    }

    void savedWasShown() {
        saved.setValue(null);
    }

    // Everything below runs on the two extra threads. They may not touch the screen or call
    // setValue. postValue hands a value over to the screen's thread.

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private void record(Session session) {
        try {
            session.recorder.record(getApplication(), MAX_WINDOWS, new AudioRecorder.Listener() {
                @Override
                public void onLevel(float loudness) {
                    level.postValue(loudness);
                }

                @Override
                public void onWindow(short[] sound) {
                    if (!session.cancelled) {
                        modelThread.execute(() -> identify(session, sound));
                    }
                }
            });
            // The model thread does its jobs in order, so this runs after the last window.
            if (!session.cancelled) {
                modelThread.execute(() -> finish(session));
            }
        } catch (RejectedExecutionException e) {
            Log.w("DetectViewModel", "The app was closed while it was listening", e);
        } catch (IOException e) {
            fail(session, e);
        }
    }

    private void identify(Session session, short[] sound) {
        try {
            if (session.cancelled || isSure(session)) {
                return;
            }
            openModels();
            if (session.collector == null) {
                session.collector = new GuessCollector(species);
            }
            session.collector.add(classifier.classify(sound), sound);
            if (isSure(session)) {
                session.recorder.stop();
            }
        } catch (IOException e) {
            session.recorder.stop();
            fail(session, e);
        }
    }

    private boolean isSure(Session session) {
        List<Guess> best = bestGuesses(session);
        return !best.isEmpty()
                && best.get(0).confidence() >= new AppPreferences(getApplication()).getThreshold();
    }

    private void finish(Session session) {
        if (session.cancelled) {
            return;
        }
        List<Guess> guesses = bestGuesses(session);
        if (guesses.isEmpty()) {
            state.postValue(State.NOTHING_FOUND);
        } else {
            detection = new Detection(guesses, session.startedAt, recent(location), null, false);
            state.postValue(State.FOUND);
        }
    }

    private List<Guess> bestGuesses(Session session) {
        if (session.collector == null) {
            return List.of();
        }
        return session.collector.best(GUESSES_TO_SHOW, weights(location));
    }

    @Nullable
    private float[] weights(@Nullable Location place) {
        return place == null ? null
                : locationFilter.weights(place.getLatitude(), place.getLongitude(), LocalDate.now());
    }

    private void openModels() throws IOException {
        if (species == null) {
            species = new SpeciesList(getApplication());
        }
        if (classifier == null) {
            classifier = new AudioClassifier(getApplication());
        }
        if (locationFilter == null) {
            locationFilter = new LocationFilter(getApplication());
        }
    }

    private void fail(Session session, IOException problem) {
        Log.e("DetectViewModel", "Listening failed", problem);
        if (!session.cancelled) {
            session.cancelled = true;
            state.postValue(State.FAILED);
        }
    }

    /** Android calls this when the app is closed for good. */
    @Override
    protected void onCleared() {
        cancelListening();
        recordingThread.shutdown();
        onlineThread.shutdown();
        // Not shutdownNow(): a model must never be closed while it is running.
        modelThread.execute(() -> {
            if (imageClassifier != null) {
                imageClassifier.close();
            }
            if (classifier != null) {
                classifier.close();
            }
            if (locationFilter != null) {
                locationFilter.close();
            }
        });
        modelThread.shutdown();
    }
}
