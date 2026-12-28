package com.yourname.birdnear.background;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.OnlineFunctions;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.data.remote.SharedSightings;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Every few hours, looks for birds that others saw near the place where the app was last used. The
 * app never reads the location while it is closed.
 */
public class NearbyCheckWorker extends Worker {

    private static final String NAME = "nearby check";
    private static final long DAY = 24L * 60 * 60 * 1000;

    public NearbyCheckWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    /** Starts or stops the checks, to match the setting. */
    public static void schedule(Context context) {
        WorkManager work = WorkManager.getInstance(context);
        if (!new AppPreferences(context).areAlertsOn() || !Cloud.isConfigured()) {
            work.cancelUniqueWork(NAME);
            return;
        }
        work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(NearbyCheckWorker.class, 3, TimeUnit.HOURS)
                        .setConstraints(new Constraints.Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED)
                                .setRequiresBatteryNotLow(true).build())
                        .build());
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        AppPreferences preferences = new AppPreferences(context);
        double[] place = preferences.getLastPlace();
        if (!preferences.areAlertsOn() || !Cloud.isConfigured() || place == null) {
            return Result.success();
        }
        String language = context.getString(R.string.language_code);
        int radius = preferences.getAlertRadiusKm();
        List<NearbyBirds.Report> reports = new ArrayList<>();
        try {
            for (SharedSighting sighting : SharedSightings.readNewest()) {
                boolean mine = Account.user() != null
                        && Account.user().getUid().equals(sighting.userId);
                if (!mine && sighting.lat != null
                        && !preferences.getBlockedUsers().contains(sighting.userId)
                        && System.currentTimeMillis() - sighting.timestamp < DAY) {
                    reports.add(new NearbyBirds.Report(sighting.speciesCode,
                            sighting.name(language), sighting.lat, sighting.lng));
                }
            }
            for (OnlineFunctions.EbirdSighting sighting
                    : OnlineFunctions.ebirdNearby(place[0], place[1], radius, language)) {
                reports.add(new NearbyBirds.Report(sighting.speciesCode, sighting.name,
                        sighting.lat, sighting.lng));
            }
        } catch (ExecutionException e) {
            Log.w("NearbyCheckWorker", "Could not read every source", e);
        } catch (InterruptedException e) {
            return Result.retry();
        }
        for (NearbyBirds.Report report : NearbyBirds.pick(reports, place[0], place[1], radius)) {
            Alerts.birdNearby(context, report.speciesCode, report.name,
                    context.getString(R.string.alert_text, radius));
        }
        return Result.success();
    }
}
