package com.yourname.birdnear.background;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AlertBirds;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.local.AppDatabase;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.data.remote.Account;
import com.yourname.birdnear.data.remote.Cloud;
import com.yourname.birdnear.data.remote.OnlineFunctions;
import com.yourname.birdnear.data.remote.SharedSighting;
import com.yourname.birdnear.data.remote.SharedSightings;
import com.yourname.birdnear.ml.SpeciesList;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Every 15 minutes, the shortest time Android allows, looks for birds that others saw near the place
 * where the app was last used. While the app is open it also runs the moment somebody shares a bird.
 * The app never reads the location while it is closed.
 */
public class NearbyCheckWorker extends Worker {

    private static final String NAME = "nearby check";
    private static final String WHOLE_DAY = "wholeDay";
    private static final int MINUTES = 15;
    private static final long HOUR = 60L * 60 * 1000;
    private static final long DAY = 24 * HOUR;
    /** Every few hours a check reads the whole day, for birds that were shared long after. */
    private static final long FULL_CHECK_EVERY = 3 * HOUR;
    /** A bird is often shared a while after it was seen, so each check looks back a bit further. */
    static final long OVERLAP = 2 * HOUR;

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
        work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE,
                new PeriodicWorkRequest.Builder(NearbyCheckWorker.class, MINUTES, TimeUnit.MINUTES)
                        .setConstraints(new Constraints.Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED)
                                .setRequiresBatteryNotLow(true).build())
                        .build());
    }

    /**
     * One check right now: when the app is opened, and when somebody shares a bird while it is open.
     *
     * @param wholeDay true to look at the last 24 hours again, also at birds that were shared late
     */
    public static void checkNow(Context context, boolean wholeDay) {
        if (!Cloud.isConfigured()) {
            return;
        }
        WorkManager.getInstance(context).enqueueUniqueWork(NAME + " now", ExistingWorkPolicy.APPEND_OR_REPLACE,
                new OneTimeWorkRequest.Builder(NearbyCheckWorker.class)
                        .setInputData(new Data.Builder().putBoolean(WHOLE_DAY, wholeDay).build())
                        .setConstraints(new Constraints.Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build());
    }

    @NonNull
    @Override
    public Result doWork() {
        // On Android 12 and older, only this context knows the language chosen in the settings.
        Context context = ContextCompat.getContextForLanguage(getApplicationContext());
        AppPreferences preferences = new AppPreferences(context);
        double[] place = preferences.getLastPlace();
        if (!preferences.areAlertsOn() || !Cloud.isConfigured() || place == null) {
            return Result.success();
        }
        String language = context.getString(R.string.language_code);
        int radius = preferences.getAlertRadiusKm();
        List<NearbyBirds.Report> reports = new ArrayList<>();
        long now = System.currentTimeMillis();
        try {
            boolean wholeDay = getInputData().getBoolean(WHOLE_DAY, false)
                    || Math.abs(now - preferences.getLastFullCheck()) >= FULL_CHECK_EVERY;
            List<SharedSighting> shared = SharedSightings.readSince(wholeDay ? now - DAY
                    : lookBackTo(now, preferences.getLastAlertCheck()));
            Map<String, SpeciesEntity> birds = shared.isEmpty() ? Map.of() : birds(context);
            Set<String> reported = preferences.getReportedPosts();
            for (SharedSighting sighting : shared) {
                // The name comes from the app's own list. Whoever posted could write anything.
                SpeciesEntity bird = birds.get(sighting.speciesCode);
                boolean mine = Account.user() != null
                        && Account.user().getUid().equals(sighting.userId);
                if (!mine && sighting.lat != null && sighting.lng != null && bird != null
                        && !reported.contains(sighting.id)
                        && !preferences.getBlockedUsers().contains(sighting.userId)) {
                    reports.add(new NearbyBirds.Report(sighting.speciesCode,
                            bird.getName(language), sighting.lat, sighting.lng,
                            sighting.timestamp));
                }
            }
            preferences.setLastAlertCheck(now);
            if (wholeDay) {
                preferences.setLastFullCheck(now);
            }
            // The server keeps eBird's answer for an hour, so there is no use in asking more often.
            if (Cloud.hasFunctions() && now - preferences.getLastEbirdCheck() >= HOUR) {
                preferences.setLastEbirdCheck(now);
                for (OnlineFunctions.EbirdSighting sighting
                        : OnlineFunctions.ebirdNearby(place[0], place[1], radius, language)) {
                    reports.add(new NearbyBirds.Report(sighting.speciesCode, sighting.name,
                            sighting.lat, sighting.lng, ebirdTime(sighting.observedAt)));
                }
            }
        } catch (ExecutionException | IOException e) {
            Log.w("NearbyCheckWorker", "Could not read every source", e);
        } catch (InterruptedException e) {
            return Result.retry();
        }
        // Birds already in "My alerts" get their newest place, however far it is.
        for (NearbyBirds.Report report : reports) {
            AlertBirds.spotted(context, report.speciesCode, report.lat, report.lng, report.seenAt);
        }
        // Birds the user already heard about today must not take the place of new ones.
        reports.removeIf(report -> Alerts.wasTold(context, report.speciesCode));
        Set<String> wanted = new HashSet<>(
                AppDatabase.getInstance(context).alertBirdDao().codes());
        for (NearbyBirds.Report report
                : NearbyBirds.pick(reports, place[0], place[1], radius, wanted)) {
            AlertBirds.record(context, report.speciesCode, report.name, report.lat, report.lng,
                    report.seenAt);
            Alerts.birdNearby(context, report.speciesCode, report.name,
                    context.getString(R.string.alert_text, radius));
        }
        return Result.success();
    }

    /** The birds the app knows, by their codes. */
    private static Map<String, SpeciesEntity> birds(Context context) throws IOException {
        SpeciesList species = new SpeciesList(context);
        Map<String, SpeciesEntity> birds = new HashMap<>();
        for (int i = 0; i < species.size(); i++) {
            SpeciesEntity bird = species.getBird(i);
            if (bird != null) {
                birds.put(bird.speciesCode, bird);
            }
        }
        return birds;
    }

    /** From when a check reads. Never more than a day, and a whole day the first time. */
    static long lookBackTo(long now, long lastCheck) {
        return Math.max(now - DAY, Math.min(now, lastCheck) - OVERLAP);
    }

    /** eBird writes times as "2026-12-29 14:05", or only the date. 0 if neither can be read. */
    static long ebirdTime(String text) {
        if (text == null) {
            return 0;
        }
        for (String pattern : new String[] {"yyyy-MM-dd HH:mm", "yyyy-MM-dd"}) {
            try {
                return new SimpleDateFormat(pattern, Locale.US).parse(text).getTime();
            } catch (ParseException e) {
                // Try the shorter form.
            }
        }
        return 0;
    }
}
