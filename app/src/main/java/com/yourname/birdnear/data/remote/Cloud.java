package com.yourname.birdnear.data.remote;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.storage.FirebaseStorage;
import com.yourname.birdnear.BuildConfig;

/**
 * The connection to Firebase. Its settings come from local.properties while the app is built. Without
 * them the app works fully on one phone, and the online parts say that they are not set up.
 */
public final class Cloud {

    private static boolean started;

    private Cloud() {
    }

    public static boolean isConfigured() {
        return started;
    }

    /** True when the app talks to the Firebase emulators on a developer's computer. */
    public static boolean isEmulator() {
        return !BuildConfig.FIREBASE_EMULATOR_HOST.isEmpty();
    }

    /**
     * True if the functions in server/functions run. They need Firebase's paid plan, so it takes the
     * line FIREBASE_FUNCTIONS=true in local.properties. What depends on them is hidden otherwise.
     */
    public static boolean hasFunctions() {
        return started && (isEmulator() || BuildConfig.FIREBASE_FUNCTIONS.equals("true"));
    }

    public static void start(Context context) {
        if (started || BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) {
            return;
        }
        FirebaseApp.initializeApp(context, new FirebaseOptions.Builder()
                .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                .setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
                .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                .build());
        if (isEmulator()) {
            String host = BuildConfig.FIREBASE_EMULATOR_HOST;
            FirebaseAuth.getInstance().useEmulator(host, 9099);
            FirebaseFirestore.getInstance().useEmulator(host, 8080);
            FirebaseStorage.getInstance().useEmulator(host, 9199);
            FirebaseFunctions.getInstance().useEmulator(host, 5001);
        }
        started = true;
    }
}
