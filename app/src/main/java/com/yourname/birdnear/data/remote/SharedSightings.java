package com.yourname.birdnear.data.remote;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/** Everything about the sightings that all users share. */
public final class SharedSightings {

    /** How many of the newest sightings are read. */
    private static final int NEWEST = 300;

    private SharedSightings() {
    }

    private static FirebaseFirestore database() {
        return FirebaseFirestore.getInstance();
    }

    /** The newest sightings of everybody. The list changes by itself while it is watched. */
    public static LiveData<List<SharedSighting>> watchNewest() {
        return new LiveData<>() {
            private ListenerRegistration listener;

            @Override
            protected void onActive() {
                Account.ensureSignedIn().addOnSuccessListener(ignored -> {
                    if (hasActiveObservers() && listener == null) {
                        listener = newest().addSnapshotListener((snapshot, problem) -> {
                            if (snapshot != null) {
                                setValue(read(snapshot));
                            }
                        });
                    }
                }).addOnFailureListener(problem -> setValue(new ArrayList<>()));
            }

            @Override
            protected void onInactive() {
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

    /** The same list, once. Waits for the internet, so call it on a background thread. */
    public static List<SharedSighting> readNewest()
            throws ExecutionException, InterruptedException {
        Tasks.await(Account.ensureSignedIn());
        return read(Tasks.await(newest().get()));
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
        Tasks.await(FirebaseStorage.getInstance().getReference(path).putFile(Uri.fromFile(file),
                new StorageMetadata.Builder().setContentType(type).build()));
        return path;
    }

    /** Downloads the photo or sound of a sighting into {@code target}. */
    public static Task<?> download(@NonNull String path, @NonNull File target) {
        return FirebaseStorage.getInstance().getReference(path).getFile(target);
    }

    /** Flags a post. After three different users do, the server hides it. */
    public static Task<Void> report(String sightingId, String reason) {
        String user = Account.user().getUid();
        Map<String, Object> report = new HashMap<>();
        report.put("sightingId", sightingId);
        report.put("userId", user);
        report.put("reason", reason);
        report.put("createdAt", System.currentTimeMillis());
        return database().collection("reports").document(sightingId + "_" + user).set(report);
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
