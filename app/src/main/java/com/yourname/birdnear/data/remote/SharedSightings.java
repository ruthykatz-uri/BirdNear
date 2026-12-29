package com.yourname.birdnear.data.remote;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageException;
import com.google.firebase.storage.StorageMetadata;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/** Everything about the sightings that all users share. */
public final class SharedSightings {

    /** How many of the newest sightings are read. */
    private static final int NEWEST = 300;
    /** The same number as in firestore.rules. */
    private static final int REPORTS_TO_HIDE = 3;
    private static final long TRY_AGAIN_MILLIS = 10_000;

    private SharedSightings() {
    }

    private static FirebaseFirestore database() {
        return FirebaseFirestore.getInstance();
    }

    /** The newest sightings of everybody. The list changes by itself while it is watched. */
    public static LiveData<List<SharedSighting>> watchNewest() {
        return watch(SharedSightings::newest);
    }

    /**
     * The same, but only birds seen since {@code age} milliseconds before the watching began. Every
     * sighting that is read counts towards the free daily limit, so ask for no more than needed.
     */
    public static LiveData<List<SharedSighting>> watchRecent(long age) {
        return watch(() -> since(System.currentTimeMillis() - age));
    }

    private static LiveData<List<SharedSighting>> watch(Supplier<Query> query) {
        return new LiveData<>() {
            private final Handler handler = new Handler(Looper.getMainLooper());
            private ListenerRegistration listener;

            @Override
            protected void onActive() {
                listen();
            }

            private void listen() {
                Account.ensureSignedIn().addOnSuccessListener(ignored -> {
                    if (hasActiveObservers() && listener == null) {
                        listener = query.get().addSnapshotListener((snapshot, problem) -> {
                            if (snapshot != null) {
                                setValue(read(snapshot));
                            }
                            if (problem != null) {
                                // Firestore gave up, for example because the user signed out and
                                // became somebody else. Start again in a moment.
                                Log.w("SharedSightings", "Stopped listening", problem);
                                stopListening();
                                handler.postDelayed(this::listen, TRY_AGAIN_MILLIS);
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
                    listener.remove();
                    listener = null;
                }
            }
        };
    }

    private static Query newest() {
        return database().collection("sightings").whereEqualTo("hidden", false)
                .orderBy("timestamp", Query.Direction.DESCENDING).limit(NEWEST);
    }

    private static Query since(long time) {
        return newest().whereGreaterThan("timestamp", time);
    }

    /** Birds seen after a moment, once. Waits for the internet: use a background thread. */
    public static List<SharedSighting> readSince(long time)
            throws ExecutionException, InterruptedException {
        Tasks.await(Account.ensureSignedIn());
        return read(Tasks.await(since(time).get()));
    }

    private static List<SharedSighting> read(QuerySnapshot snapshot) {
        List<SharedSighting> sightings = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            SharedSighting sighting = document.toObject(SharedSighting.class);
            if (sighting != null) {
                sighting.id = document.getId();
                sightings.add(sighting);
            }
        }
        return sightings;
    }

    /**
     * Posts a sighting, with its photo and sound if they exist. It waits until the server has it, so
     * call it on a background thread. Only signed-in users may post.
     *
     * <p>A Firebase project on the free plan has no room for files. The bird is then posted without
     * them, because that is what the others need for their alerts.
     */
    public static void post(SharedSighting sighting, File photo, File sound)
            throws ExecutionException, InterruptedException {
        String folder = "media/" + sighting.userId + "/" + sighting.id;
        sighting.photoUrl = upload(photo, folder + ".jpg", "image/jpeg");
        sighting.audioUrl = upload(sound, folder + ".wav", "audio/wav");
        Tasks.await(database().collection("sightings").document(sighting.id).set(sighting));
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

    /** Removes everything a user posted, and their private document. Needs internet. */
    static Task<Void> deleteAllOf(String userId) {
        return database().collection("sightings").whereEqualTo("userId", userId)
                .get(Source.SERVER)
                .onSuccessTask(posts -> {
                    List<Task<Void>> deletions = new ArrayList<>();
                    for (DocumentSnapshot post : posts.getDocuments()) {
                        deletions.add(post.getReference().delete());
                    }
                    deletions.add(database().collection("users").document(userId).delete());
                    return Tasks.whenAll(deletions);
                });
    }

    /** Flags a post, and hides it from everyone when three users did. The rules check the count. */
    public static Task<Void> report(String sightingId, String reason) {
        String user = Account.user().getUid();
        Map<String, Object> report = new HashMap<>();
        report.put("sightingId", sightingId);
        report.put("userId", user);
        report.put("reason", reason);
        report.put("createdAt", System.currentTimeMillis());
        DocumentReference post = database().collection("sightings").document(sightingId);
        DocumentReference mine =
                database().collection("reports").document(sightingId + "_" + user);
        return database().runTransaction(transaction -> {
            Long before = transaction.get(post).getLong("reportCount");
            long count = (before == null ? 0 : before) + 1;
            transaction.set(mine, report);
            transaction.update(post, "reportCount", count, "hidden", count >= REPORTS_TO_HIDE);
            return null;
        });
    }

    /** Removes the user's own post when only its id is known. Without internet it waits. */
    public static void delete(String sightingId) {
        DocumentReference post = database().collection("sightings").document(sightingId);
        post.get().addOnCompleteListener(found -> {
            SharedSighting sighting = found.isSuccessful() && found.getResult().exists()
                    ? found.getResult().toObject(SharedSighting.class) : null;
            if (sighting == null) {
                post.delete();
            } else {
                sighting.id = sightingId;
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
        return database().collection("sightings").document(sighting.id).delete();
    }
}
