package com.fyporbit.app.ui.auth;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.core.splashscreen.SplashScreen;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityWelcomeBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.dashboard.DashboardActivity;
import com.fyporbit.app.ui.widget.Motion;
import com.fyporbit.app.ui.widget.MotionPrefs;

/**
 * Launch screen and permanent ROOT of the app's task (launchMode singleTask).
 * <p>
 * Why root: Android brings an app that is still in memory back to its last screen when the icon is
 * tapped, so a normal splash only shows on a cold start. Because this activity stays at the bottom
 * of the task, tapping the icon delivers {@link #onNewIntent}: the screens above are cleared and the
 * orbit intro plays again, then the saved session decides Dashboard or Login. Opening the app from
 * Recents is different: it still returns to the exact screen the user left.
 * <p>
 * Every "start fresh" navigation (sign in, sign up, sign out) goes through {@link #route}, which
 * re-creates this activity as the root and immediately forwards to the destination.
 */
public class WelcomeActivity extends SecureActivity {

    private static final long SHOW_MILLIS = 2800L;
    private static final long RETURN_MILLIS = 1000L;
    private static final String EXTRA_ROUTE = "com.fyporbit.app.ROUTE";
    private static final String EXTRA_FORWARD = "com.fyporbit.app.FORWARD";

    private final Handler handler = new Handler(Looper.getMainLooper());
    @Nullable private ActivityWelcomeBinding binding;
    @Nullable private Class<?> destination;   // known once the session check finishes
    private boolean minTimeDone;
    private boolean left;                       // the destination screen was started on top of us
    private boolean stoppedSinceLeaving;        // the destination covered us at least once
    private boolean replayIntro;                // the launcher icon was tapped again

    /** Start {@code destination} as a fresh task, with this activity kept underneath as the root. */
    public static Intent route(Context c, Class<?> destination, @Nullable Bundle extras) {
        Intent i = new Intent(c, WelcomeActivity.class)
                .putExtra(EXTRA_ROUTE, destination.getName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (extras != null) i.putExtra(EXTRA_FORWARD, extras);
        return i;
    }

    @Override
    protected boolean requiresSession() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        if (getIntent().hasExtra(EXTRA_ROUTE)) {
            forward(getIntent());                 // sign in / sign up / sign out: no intro
        } else {
            showIntro();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra(EXTRA_ROUTE)) {
            forward(intent);
        } else {
            replayIntro = true;                   // icon tapped while the app was in memory
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (replayIntro) {
            replayIntro = false;
            showIntro();
        } else if (left && stoppedSinceLeaving) {
            finish();                             // user pressed Back on the first screen: leave the app
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (left) stoppedSinceLeaving = true;
    }

    private void forward(Intent intent) {
        String name = intent.getStringExtra(EXTRA_ROUTE);
        Class<?> target = LoginActivity.class;
        try {
            if (name != null) target = Class.forName(name);
        } catch (ClassNotFoundException ignored) {
            // fall back to the sign-in page
        }
        Intent next = new Intent(this, target);
        Bundle extras = intent.getBundleExtra(EXTRA_FORWARD);
        if (extras != null) next.putExtras(extras);
        left = true;
        stoppedSinceLeaving = false;
        startActivity(next);
        overridePendingTransition(0, 0);
    }

    private void showIntro() {
        handler.removeCallbacksAndMessages(null);
        left = false;
        stoppedSinceLeaving = false;
        minTimeDone = false;
        destination = null;
        binding = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.root.setOnClickListener(v -> {
            minTimeDone = true;
            maybeLeave();
        });
        checkSession();
        // Start the visible timer only once the screen is actually drawn (after the system splash),
        // so the orbit is on screen for the full time.
        binding.root.post(this::startIntro);
    }

    private void startIntro() {
        if (binding == null) return;
        boolean motion = MotionPrefs.animationsEnabled(this);
        // full intro on the very first launch, a short one afterwards (the app should feel quick)
        android.content.SharedPreferences prefs = getSharedPreferences("welcome", MODE_PRIVATE);
        boolean first = !prefs.getBoolean("seen", false);
        if (first) prefs.edit().putBoolean("seen", true).apply();
        long wait = !motion ? 600L : first ? SHOW_MILLIS : RETURN_MILLIS;
        if (motion) {
            Motion.flyIn(binding.headline, 150);
            Motion.flowingGradientText(binding.headline, getColor(R.color.grad_start), getColor(R.color.grad_mid), getColor(R.color.orbit_cyan));
            Motion.flyIn(binding.brand, 0);
            ObjectAnimator.ofInt(binding.progress, "progress", 0, 100).setDuration(wait).start();
        } else {
            binding.progress.setProgressCompat(100, false);
        }
        handler.postDelayed(() -> {
            minTimeDone = true;
            maybeLeave();
        }, wait);
    }

    private void checkSession() {
        ServiceLocator sl = ServiceLocator.get(this);
        if (sl.sessionManager().peekUser() != null) {
            destination = DashboardActivity.class;
            return;
        }
        sl.authRepository().restoreSession(new Callback<User>() {
            @Override
            public void onSuccess(@Nullable User user) {
                if (user != null) sl.sessionManager().start(user);
                destination = user != null ? DashboardActivity.class : LoginActivity.class;
                maybeLeave();
            }

            @Override
            public void onError(AppError error) {
                destination = LoginActivity.class; // login screen explains and lets them retry
                maybeLeave();
            }
        });
    }

    private void maybeLeave() {
        if (left || !minTimeDone || destination == null || isFinishing()) return;
        left = true;
        stoppedSinceLeaving = false;
        startActivity(new Intent(this, destination));       // on top of this root, not a new task
        overridePendingTransition(R.anim.orbit_enter, R.anim.orbit_exit);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
