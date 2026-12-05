package com.fyporbit.app;

import android.app.Application;
import android.util.Log;

import com.fyporbit.app.ui.common.ThemePrefs;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.storage.FirebaseStorage;

/**
 * Starts Firebase once per process.
 * - Hosted: app/google-services.json present and fypOrbit.useEmulator=false.
 * - Local:  debug build pointed at the Firebase Emulator Suite with the fictional project demo-fyp-orbit.
 */
public class FypOrbitApp extends Application {

    private static final String TAG = "FypOrbitApp";
    private static final int AUTH_PORT = 9099;
    private static final int FIRESTORE_PORT = 8080;
    private static final int STORAGE_PORT = 9199;
    private static final long STORAGE_RETRY_MS = 20_000L;

    @Override
    public void onCreate() {
        super.onCreate();
        ThemePrefs.apply(this);
        initFirebase();
    }

    private void initFirebase() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            // No google-services.json: build options for the local demo project. A "demo-" project id
            // can only ever reach emulators, never a real cloud project.
            FirebaseOptions options = new FirebaseOptions.Builder()
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setApplicationId("1:000000000000:android:0000000000000000")
                    .setApiKey("demo-api-key-not-secret")
                    .setStorageBucket(BuildConfig.FIREBASE_PROJECT_ID + ".appspot.com")
                    .build();
            FirebaseApp.initializeApp(this, options);
        }

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        // Memory-only cache: no Firestore records are written to the phone's disk, so a second
        // account on the same phone cannot read leftovers of the first one.
        FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build();
        firestore.setFirestoreSettings(settings);

        // Without internet the Storage SDK silently retries for ~10 minutes. Give up after 20 s
        // so the user gets a clear "no internet, retry" message instead of an endless spinner.
        FirebaseStorage storage = FirebaseStorage.getInstance();
        storage.setMaxUploadRetryTimeMillis(STORAGE_RETRY_MS);
        storage.setMaxDownloadRetryTimeMillis(STORAGE_RETRY_MS);
        storage.setMaxOperationRetryTimeMillis(STORAGE_RETRY_MS);

        if (BuildConfig.USE_FIREBASE_EMULATOR) {
            String host = BuildConfig.EMULATOR_HOST;
            FirebaseAuth.getInstance().useEmulator(host, AUTH_PORT);
            firestore.useEmulator(host, FIRESTORE_PORT);
            storage.useEmulator(host, STORAGE_PORT);
            Log.i(TAG, "Using Firebase emulators at " + host);
        }
    }
}
