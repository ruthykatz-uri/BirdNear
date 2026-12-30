package com.yourname.birdnear.data.remote;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageException;
import com.google.firebase.storage.StorageMetadata;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.ml.SpeciesList;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/** Everything about the sightings that all users share. */
public final class SharedSightings {

    /** How many of the newest sightings are read. */
    private static final int NEWEST = 300;
    /** The same number as in database.rules.json. */
    private static final int REPORTS_TO_HIDE = 3;
    /** How often a report is tried when others report the same post at the same moment. */
    private static final int REPORT_TRIES = 4;
    private static final long TRY_AGAIN_MILLIS = 10_000;

    /** Every bird the app knows, by its code. */
    private static Map<String, SpeciesEntity> birds;

    private SharedSightings() {
    }

    private static DatabaseReference database() {
        return Cloud.database();
    }

    private static DatabaseReference sighting(String id) {
        return database().child("sightings").child(id);
    }

    /** The newest sightings of everybody. The list changes by itself while it is watched. */
    public static LiveData<List<SharedSighting>> watchNewest() {
        return watch(SharedSightings::newest);
    }

    /**
     * The same, but only birds seen since {@code age} milliseconds before the watching began. Every
     * sighting that is read counts towards the free monthly limit, so ask for no more than needed.
     */
    public static LiveData<List<SharedSighting>> watchRecent(long age) {
        return watch(() -> since(System.currentTimeMillis() - age));
    }

    private static LiveData<List<SharedSighting>> watch(Supplier<Query> query) {
        return new LiveData<>() {
            private final Handler handler = new Handler(Looper.getMainLooper());
            private Query listened;
            private ValueEventListener listener;

            @Override
            protected void onActive() {
                listen();
            }

            private void listen() {
                Account.ensureSignedIn().addOnSuccessListener(ignored -> {
                    if (hasActiveObservers() && listener == null) {
                        listened = query.get();
                        listener = listened.addValueEventListener(new ValueEventListener() {
                            @Override
                            public void onDataChange(@NonNull DataSnapshot snapshot) {
                                setValue(read(snapshot));
                            }

                            @Override
                            public void onCancelled(@NonNull DatabaseError problem) {
                                // The server refused, for example because the user signed out and
                                // became somebody else. Start again in a moment.
                                Log.w("SharedSightings", "Stopped listening",
                                        problem.toException());
                                stopListening();
                                handler.postDelayed(() -> listen(), TRY_AGAIN_MILLIS);
                            }
                        });
                    }
                }).addOnFailureListener(problem -> setValue(new ArrayList<>()));
            }

            @Override
            protected void onInactive() {
                handler.removeCallbacksAndMessages(null);
                stopListening();
            }

            private void stopListening() {
                if (listener != null) {
                    listened.removeEventListener(listener);
                    listener = null;
                }
            }
        };
    }

    /** Hidden posts have no "shownAt", so a list that starts at 1 leaves them out. */
    private static Query newest() {
        return since(1);
    }

    private static Query since(long time) {
        return database().child("sightings").orderByChild("shownAt").startAt(time)
                .limitToLast(NEWEST);
    }

    /** Birds seen after a moment, once. Waits for the internet: use a background thread. */
    public static List<SharedSighting> readSince(long time)
            throws ExecutionException, InterruptedException {
        Tasks.await(Account.ensureSignedIn());
        return read(Tasks.await(since(time).get()));
    }

    /** The database gives the oldest first. The app wants the newest first. */
    private static List<SharedSighting> read(DataSnapshot snapshot) {
        List<SharedSighting> sightings = new ArrayList<>();
        for (DataSnapshot child : snapshot.getChildren()) {
            SharedSighting sighting = readOne(child);
            if (sighting != null) {
                sightings.add(sighting);
            }
        }
        Collections.reverse(sightings);
        return sightings;
    }

    private static SharedSighting readOne(DataSnapshot snapshot) {
        try {
            SharedSighting sighting = snapshot.getValue(SharedSighting.class);
            if (sighting != null) {
                sighting.id = snapshot.getKey();
            }
            return sighting != null && useOwnNames(sighting, birds()) ? sighting : null;
        } catch (DatabaseException e) {
            Log.w("SharedSightings", "A post could not be read", e);
            return null;
        }
    }

    /**
     * Anybody can post, and could write anything as the name of a bird. So the names that the user
     * sees come from the app's own list.
     *
     * @return false if the app does not know such a bird
     */
    static boolean useOwnNames(SharedSighting sighting, Map<String, SpeciesEntity> birds) {
        SpeciesEntity bird = birds.get(sighting.speciesCode);
        if (bird == null) {
            return false;
        }
        sighting.scientificName = bird.scientificName;
        sighting.nameEn = bird.nameEn;
        sighting.nameHe = bird.nameHe;
        return true;
    }

    /** Reads the list the first time. {@link Cloud} asks for it early, on another thread. */
    static synchronized Map<String, SpeciesEntity> birds() {
        if (birds == null) {
            Map<String, SpeciesEntity> read = new HashMap<>();
            try {
                SpeciesList list = new SpeciesList(FirebaseApp.getInstance().getApplicationContext());
                for (int i = 0; i < list.size(); i++) {
                    if (list.getBird(i) != null) {
                        read.put(list.getBird(i).speciesCode, list.getBird(i));
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e); // It is a part of the app, so it is always there.
            }
            birds = read;
        }
        return birds;
    }

    /**
     * Posts a sighting, with its photo and sound if they exist. It waits until the server has it, so
     * call it on a background thread.
     *
     * <p>A Firebase project on the free plan has no room for files. The bird is then posted without
     * them, because that is what the others need for their alerts.
     */
    public static void post(SharedSighting sighting, File photo, File sound)
            throws ExecutionException, InterruptedException {
        String folder = "media/" + sighting.userId + "/" + sighting.id;
        sighting.photoUrl = upload(photo, folder + ".jpg", "image/jpeg");
        sighting.audioUrl = upload(sound, folder + ".wav", "audio/wav");
        sighting.shownAt = sighting.timestamp;
        try {
            Tasks.await(sighting(sighting.id).setValue(sighting));
        } catch (ExecutionException e) {
            // The rules refuse to post twice. If the connection broke before the server's answer
            // arrived, the post is there already.
            if (!isPosted(sighting)) {
                throw e;
            }
        }
    }

    private static boolean isPosted(SharedSighting sighting) throws InterruptedException {
        try {
            SharedSighting found = readOne(Tasks.await(sighting(sighting.id).get()));
            return found != null && sighting.userId.equals(found.userId);
        } catch (ExecutionException e) {
            return false;
        }
    }

    private static String upload(File file, String path, String type)
            throws ExecutionException, InterruptedException {
        if (file == null || !file.exists()) {
            return null;
        }
        try {
            Tasks.await(FirebaseStorage.getInstance().getReference(path).putFile(Uri.fromFile(file),
                    new StorageMetadata.Builder().setContentType(type).build()));
            return path;
        } catch (ExecutionException e) {
            if (isWorthRetrying(e.getCause())) {
                throw e;
            }
            Log.w("SharedSightings", "The server did not take a file, so it is left out", e);
            return null;
        }
    }

    /** True if the internet was the problem, and not the server's answer. */
    static boolean isWorthRetrying(Throwable problem) {
        if (!(problem instanceof StorageException)) {
            return true;
        }
        int code = ((StorageException) problem).getErrorCode();
        return code == StorageException.ERROR_RETRY_LIMIT_EXCEEDED
                || code == StorageException.ERROR_CANCELED;
    }

    /** Downloads the photo or sound of a sighting into {@code target}. */
    public static Task<?> download(@NonNull String path, @NonNull File target) {
        return FirebaseStorage.getInstance().getReference(path).getFile(target);
    }

    /** Removes everything a user posted, and their private profile. Needs internet. */
    static Task<List<String>> deleteAllOf(String userId) {
        return database().child("sightings").orderByChild("userId").equalTo(userId).get()
                .onSuccessTask(posts -> {
                    List<String> ids = new ArrayList<>();
                    List<Task<Void>> deletions = new ArrayList<>();
                    for (DataSnapshot post : posts.getChildren()) {
                        ids.add(post.getKey());
                        deletions.add(post.getRef().removeValue());
                    }
                    deletions.add(database().child("users").child(userId).removeValue());
                    return Tasks.whenAll(deletions).onSuccessTask(done -> Tasks.forResult(ids));
                });
    }

    /**
     * Flags a post or the person who shared it. A post is hidden from everyone when three users with
     * a Google account flagged it. The rules check the count.
     *
     * <p>Anybody can get a new anonymous account at any time and could hide every post that way. So a
     * report without a Google account is kept for the developer to read, but does not count.
     */
    public static Task<Void> report(String sightingId, String reason) {
        return Account.ensureSignedIn()
                .onSuccessTask(ready -> report(sightingId, reason, REPORT_TRIES));
    }

    private static Task<Void> report(String sightingId, String reason, int tries) {
        String user = Account.user().getUid();
        Map<String, Object> report = new HashMap<>();
        report.put("sightingId", sightingId);
        report.put("userId", user);
        report.put("reason", reason);
        report.put("createdAt", System.currentTimeMillis());
        return sighting(sightingId).child("reportCount").get().onSuccessTask(before -> {
            Long reports = before.getValue(Long.class);
            long count = (reports == null ? 0 : reports) + 1;
            String post = "sightings/" + sightingId;
            // All of these are saved together, or none of them.
            Map<String, Object> changes = new HashMap<>();
            changes.put("reports/" + sightingId + "_" + user, report);
            if (Account.isSignedInWithGoogle()) {
                changes.put(post + "/reportCount", count);
                if (count >= REPORTS_TO_HIDE) {
                    changes.put(post + "/hidden", true);
                    changes.put(post + "/shownAt", null);
                }
            }
            return database().updateChildren(changes);
        }).continueWithTask(saved -> saved.isSuccessful() || tries <= 1 ? saved
                // Somebody else may have reported it in between, so count again.
                : report(sightingId, reason, tries - 1));
    }

    /** Removes the user's own post when only its id is known. Without internet it waits. */
    public static void delete(String sightingId) {
        sighting(sightingId).get().addOnCompleteListener(found -> {
            SharedSighting sighting = found.isSuccessful() ? readOne(found.getResult()) : null;
            if (sighting == null) {
                sighting(sightingId).removeValue();
            } else {
                delete(sighting);
            }
        });
    }

    /** Removes the user's own post. */
    public static Task<Void> delete(SharedSighting sighting) {
        for (String path : new String[] {sighting.photoUrl, sighting.audioUrl}) {
            if (path != null) {
                FirebaseStorage.getInstance().getReference(path).delete();
            }
        }
        return sighting(sighting.id).removeValue();
    }
}
