package com.fyporbit.app.ui.base;

import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.security.SessionGuard;
import com.fyporbit.app.ui.auth.LoginActivity;

/**
 * Parent of every screen (Template Method pattern): shared security behaviour lives here once.
 * - Release builds block screenshots and the recent-apps preview (FLAG_SECURE).
 * - Screens that need a session send the user back to login when there is no user in memory
 *   (e.g. after process death) or after the inactivity timeout.
 */
public abstract class SecureActivity extends AppCompatActivity {

    public static final String EXTRA_NOTICE = "com.fyporbit.app.NOTICE";

    /** Subclasses say whether a signed-in user is required to stay on the screen. */
    protected abstract boolean requiresSession();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!BuildConfig.DEBUG) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ServiceLocator locator = ServiceLocator.get(this);
        SessionGuard guard = locator.sessionGuard();
        if (requiresSession()) {
            if (locator.sessionManager().peekUser() == null) {
                goToLogin(null);
                return;
            }
            if (guard.isExpired()) {
                signOutAndGoToLogin("Signed out after 15 minutes of inactivity.");
                return;
            }
        }
        guard.touch();
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        ServiceLocator.get(this).sessionGuard().touch();
    }

    protected void signOutAndGoToLogin(@Nullable String notice) {
        ServiceLocator locator = ServiceLocator.get(this);
        locator.authRepository().signOut();
        locator.sessionManager().clear();
        goToLogin(notice);
    }

    private void goToLogin(@Nullable String notice) {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (notice != null) intent.putExtra(EXTRA_NOTICE, notice);
        startActivity(intent);
        finish();
    }
}
