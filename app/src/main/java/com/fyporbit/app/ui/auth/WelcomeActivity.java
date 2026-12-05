package com.fyporbit.app.ui.auth;

import android.animation.ObjectAnimator;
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
 * Launch screen: shows the FYP orbit while the saved session is checked in the background, then
 * goes to the dashboard (signed in) or the sign-in page (signed out). Tap to skip the wait.
 */
public class WelcomeActivity extends SecureActivity {

    private static final long SHOW_MILLIS = 2800L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ActivityWelcomeBinding binding;
    @Nullable private Class<?> destination;   // known once the session check finishes
    private boolean minTimeDone;
    private boolean left;

    @Override
    protected boolean requiresSession() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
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
        boolean motion = MotionPrefs.animationsEnabled(this);
        long wait = motion ? SHOW_MILLIS : 600L;
        if (motion) {
            Motion.flyIn(binding.headline, 150);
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
        if (left || !minTimeDone || destination == null) return;
        left = true;
        Intent next = new Intent(this, destination);
        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(next);
        overridePendingTransition(R.anim.orbit_enter, R.anim.orbit_exit);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
