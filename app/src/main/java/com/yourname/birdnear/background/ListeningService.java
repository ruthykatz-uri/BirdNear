package com.yourname.birdnear.background;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.BatteryManager;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AlertBirds;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.SightingRepository;
import com.yourname.birdnear.ml.AudioClassifier;
import com.yourname.birdnear.ml.AudioRecorder;
import com.yourname.birdnear.ml.Guess;
import com.yourname.birdnear.ml.GuessCollector;
import com.yourname.birdnear.ml.LocationFilter;
import com.yourname.birdnear.ml.SpeciesList;
import com.yourname.birdnear.ui.MainActivity;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Listens while the screen is off or other apps are used. A "foreground service" is work that Android
 * lets run for a long time because the user sees it: a notification with a Stop button stays on.
 *
 * <p>Android allows it to start only from a visible screen, so the user turns it on there.
 */
public class ListeningService extends Service {

    private static final String STOP = "stop";
    private static final int NOTIFICATION_ID = 1;
    private static final int STOPPED_ID = 2;
    /** Renewed in every round. If the service ever hangs, the phone sleeps again after this. */
    private static final long LONGEST_WAKE = 10L * 60 * 1000;

    private static final MutableLiveData<Boolean> running = new MutableLiveData<>(false);

    /** True while another part of the app is using the microphone. */
    private static volatile boolean microphoneBusy;

    /** True while the app plays a bird's sound, which must not count as a bird outside. */
    private static volatile boolean soundPlaying;

    private volatile boolean stopped;
    private volatile AudioRecorder recorder;
    private Thread thread;
    private PowerManager.WakeLock wakeLock;

    public static LiveData<Boolean> isRunning() {
        return running;
    }

    public static void setMicrophoneBusy(boolean busy) {
        microphoneBusy = busy;
    }

    public static void setSoundPlaying(boolean playing) {
        soundPlaying = playing;
    }

    public static void start(Context context) {
        ContextCompat.startForegroundService(context, new Intent(context, ListeningService.class));
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, ListeningService.class));
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return START_NOT_STICKY;
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID,
                notification(R.string.listening_notification_text),
                android.os.Build.VERSION.SDK_INT >= 30
                        ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE : 0);
        if (thread == null) {
            wakeLock = getSystemService(PowerManager.class)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "birdnear:listening");
            wakeLock.setReferenceCounted(false);
            wakeLock.acquire(LONGEST_WAKE);
            running.setValue(true);
            thread = new Thread(this::listen);
            thread.start();
        }
        // "Not sticky": if Android stops the app, it does not start recording again by itself.
        return START_NOT_STICKY;
    }

    /** @param text says what the service is doing now */
    private Notification notification(int text) {
        Intent stop = new Intent(this, ListeningService.class).setAction(STOP);
        return new NotificationCompat.Builder(this, Alerts.LISTENING_CHANNEL)
                .setSmallIcon(R.drawable.ic_mic)
                .setContentTitle(text(R.string.listening_notification_title))
                .setContentText(text(text))
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(R.drawable.ic_stop, text(R.string.stop_button),
                        PendingIntent.getService(this, 0, stop, PendingIntent.FLAG_IMMUTABLE))
                .build();
    }

    /** A text in the language chosen in the settings, also on Android 12 and older. */
    private String text(int id, Object... parts) {
        return ContextCompat.getContextForLanguage(this).getString(id, parts);
    }

    /** Stops, and says so: the user may count on it while the phone is in a pocket. */
    private void giveUp(int reason) {
        if (!stopped) {
            Alerts.show(this, Alerts.NEARBY_CHANNEL, STOPPED_ID,
                    text(R.string.listening_stopped), text(reason), null);
        }
        stopSelf();
    }

    /** The loop of the service. It runs on its own thread until the service is stopped. */
    private void listen() {
        AppPreferences preferences = new AppPreferences(this);
        SightingRepository repository = new SightingRepository(this);
        ListeningRules rules = new ListeningRules();
        try (AudioClassifier classifier = new AudioClassifier(this);
             LocationFilter filter = new LocationFilter(this)) {
            SpeciesList species = new SpeciesList(this);
            boolean paused = false;
            while (!stopped) {
                wakeLock.acquire(LONGEST_WAKE);
                if (batteryIsTooLow()) {
                    giveUp(R.string.listening_stopped_battery);
                    break;
                }
                boolean rightHour = ListeningRules.isListeningHour(LocalTime.now().getHour(),
                        preferences.getListenFromHour(), preferences.getListenToHour());
                // Outside the chosen hours the notification says so, instead of "listening".
                if (rightHour == paused) {
                    paused = !rightHour;
                    getSystemService(NotificationManager.class).notify(NOTIFICATION_ID,
                            notification(paused ? R.string.listening_paused
                                    : R.string.listening_notification_text));
                }
                if (rightHour && !microphoneBusy && !soundPlaying) {
                    listenOnce(classifier, filter, species, preferences, repository, rules);
                }
                Thread.sleep(ListeningRules.PAUSE_MILLIS);
            }
        } catch (InterruptedException e) {
            // The service is being stopped.
        } catch (IOException | SecurityException e) {
            Log.e("ListeningService", "Listening failed", e);
            giveUp(R.string.listening_failed);
        } finally {
            // onDestroy may have run while the loop was renewing it.
            if (stopped) {
                wakeLock.release();
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission") // Checked before the thread starts.
    private void listenOnce(AudioClassifier classifier, LocationFilter filter, SpeciesList species,
            AppPreferences preferences, SightingRepository repository, ListeningRules rules)
            throws IOException {
        short[][] heard = new short[1][];
        recorder = new AudioRecorder();
        if (stopped) {
            return;
        }
        recorder.record(this, 1, new AudioRecorder.Listener() {
            @Override
            public void onLevel(float level) {
            }

            @Override
            public void onWindow(short[] sound) {
                heard[0] = sound;
            }
        });
        if (heard[0] == null || stopped || soundPlaying) {
            return;
        }
        GuessCollector collector = new GuessCollector(species);
        collector.add(classifier.classify(heard[0]), heard[0]);
        double[] place = preferences.getFreshPlace();
        // An older place is good enough to know which birds live in the area, but not to say where
        // this one was.
        double[] area = preferences.getLastPlace();
        float[] weights = area == null ? null
                : filter.weights(area[0], area[1], LocalDate.now());
        List<Guess> best = collector.best(1, weights);
        long now = System.currentTimeMillis();
        Log.d("ListeningService", "Heard: " + (best.isEmpty() ? "no bird"
                : best.get(0).species().nameEn + " " + best.get(0).confidence()));
        if (best.isEmpty() || best.get(0).confidence() < Math.max(preferences.getThreshold(),
                ListeningRules.LEAST_SURE_TO_SAVE)
                || !rules.shouldSave(best.get(0).species().speciesCode, now)) {
            return;
        }
        Guess guess = best.get(0);
        Location location = null;
        if (place != null) {
            location = new Location("last known");
            location.setLatitude(place[0]);
            location.setLongitude(place[1]);
        }
        repository.saveHeardBird(guess, now, location);
        String code = guess.species().speciesCode;
        // This is an alert too, so the bird and its place show up in "My alerts".
        AlertBirds.record(this, code, guess.species().nameEn,
                place == null ? null : place[0], place == null ? null : place[1], now);
        Alerts.show(this, Alerts.NEARBY_CHANNEL, code.hashCode(),
                text(R.string.heard_title, guess.species().getName(
                        text(R.string.language_code))),
                text(R.string.heard_text), code);
    }

    private boolean batteryIsTooLow() {
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) {
            return false;
        }
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 100);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        boolean charging = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        return ListeningRules.batteryIsTooLow(level * 100 / scale, charging);
    }

    @Override
    public void onDestroy() {
        stopped = true;
        AudioRecorder current = recorder;
        if (current != null) {
            current.stop();
        }
        if (thread != null) {
            thread.interrupt();
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        running.setValue(false);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null; // No screen talks to the service directly.
    }
}
