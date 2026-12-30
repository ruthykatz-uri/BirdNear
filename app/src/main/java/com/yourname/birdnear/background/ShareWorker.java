package com.yourname.birdnear.background;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.PhotoFiles;
import com.yourname.birdnear.data.PublicPlace;
import com.yourname.birdnear.data.SoundClips;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.data.remote.SharedSightings;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Posts one saved sighting. WorkManager runs it when the phone has internet, even if the app was
 * closed meanwhile, and tries again if it fails.
 */
public class ShareWorker extends Worker {

    private static final String SIGHTING_ID = "sightingId";
    private static final String USER_ID = "userId";
    private static final int TRIES = 5;

    public ShareWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    /** Asks WorkManager to post a sighting as soon as there is internet. */
    public static void share(Context context, String sightingId) {
        OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(ShareWorker.class)
                .setInputData(new Data.Builder().putString(SIGHTING_ID, sightingId)
                        .putString(USER_ID, Account.user() == null ? null
                                : Account.user().getUid()).build())
                .setConstraints(new Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build();
        WorkManager.getInstance(context)
                .enqueueUniqueWork("share " + sightingId, ExistingWorkPolicy.KEEP, work);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        String id = getInputData().getString(SIGHTING_ID);
        if (id == null || !Cloud.isConfigured()) {
            return Result.failure();
        }
        FirebaseUser user;
        try {
            Tasks.await(Account.ensureSignedIn());
            user = Account.user();
        } catch (ExecutionException e) {
            Log.w("ShareWorker", "Could not get a user to share as", e);
            return getRunAttemptCount() < TRIES ? Result.retry() : Result.failure();
        } catch (InterruptedException e) {
            return Result.retry();
        }
        if (user == null) {
            return Result.retry(); // Signed out just now. A new anonymous user is on its way.
        }
        // The user may have changed their mind, or their account, while the phone was offline.
        String author = getInputData().getString(USER_ID);
        if (!new AppPreferences(context).isSharing()
                || author != null && !author.equals(user.getUid())) {
            return Result.failure();
        }
        AppDatabase database = AppDatabase.getInstance(context);
        SightingEntity saved = database.sightingDao().find(id);
        if (saved == null) {
            return Result.failure(); // It was deleted meanwhile.
        }
        try {
            SharedSighting post = toPost(saved, database.speciesDao().find(saved.speciesCode));
            post.userId = user.getUid();
            post.userName = shorten(Account.name()); // Null for somebody who never signed in.
            SharedSightings.post(post, new PhotoFiles(context).get(id),
                    new SoundClips(context).get(id));
            database.sightingDao().markPublic(id);
            return Result.success();
        } catch (ExecutionException e) {
            Log.w("ShareWorker", "Could not share a sighting", e);
            return getRunAttemptCount() < TRIES ? Result.retry() : Result.failure();
        } catch (InterruptedException e) {
            return Result.retry();
        }
    }

    /** What the others get to see: the place is made less exact here, before it leaves the phone. */
    static SharedSighting toPost(SightingEntity saved, SpeciesEntity species) {
        SharedSighting post = new SharedSighting();
        post.id = saved.id;
        post.speciesCode = saved.speciesCode;
        post.scientificName = saved.scientificName;
        if (species != null) {
            post.nameEn = species.nameEn;
            post.nameHe = species.nameHe;
        }
        post.confidence = saved.confidence;
        post.source = saved.source.name();
        post.timestamp = saved.timestamp;
        if (saved.lat != null && saved.lng != null) {
            post.lat = PublicPlace.blur(saved.lat, saved.speciesCode);
            post.lng = PublicPlace.blur(saved.lng, saved.speciesCode);
            post.geohash = GeoFireUtils.getGeoHashForLocation(
                    new GeoLocation(post.lat, post.lng), 5);
        }
        return post;
    }

    static String shorten(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        // Only the first name is shown to strangers.
        String first = name.trim().split("\\s+")[0];
        return first.length() > 40 ? first.substring(0, 40) : first;
    }
}
