package com.fyporbit.app.ui.base;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.security.SessionGuard;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.auth.LoginActivity;
import com.fyporbit.app.ui.widget.AuroraBackgroundView;
import com.fyporbit.app.ui.widget.Motion;

import java.util.Set;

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

    /**
     * Roles allowed to open this screen, or null for any signed-in role. This is a UX guard only;
     * the real enforcement is firestore.rules / storage.rules on the server.
     */
    @Nullable
    protected Set<Role> allowedRoles() {
        return null;
    }

    /** The signed-in user (non-null on screens that require a session, after onResume checks). */
    @Nullable
    protected User currentUser() {
        return ServiceLocator.get(this).sessionManager().peekUser();
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!BuildConfig.DEBUG) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    // ---------- look & feel: every screen sits on the animated aurora ----------

    @Override
    public void setContentView(int layoutResID) {
        FrameLayout root = auroraRoot();
        getLayoutInflater().inflate(layoutResID, root, true);
        super.setContentView(root);
        Motion.makePressable(root);
    }

    @Override
    public void setContentView(View view) {
        setContentView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        FrameLayout root = auroraRoot();
        root.addView(view, params);
        super.setContentView(root);
        getWindow().setBackgroundDrawable(null);   // the aurora covers the screen: no extra full-screen fill
        Motion.makePressable(view);       // springy press on every button of the layout
    }

    /** A full-screen frame whose first (bottom) child is the aurora; the screen's layout goes on top. */
    private FrameLayout auroraRoot() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new AuroraBackgroundView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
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
            Set<Role> allowed = allowedRoles();
            User user = locator.sessionManager().peekUser();
            if (allowed != null && user != null && !allowed.contains(user.getRole())) {
                Toast.makeText(this, "This screen is not available for your role.", Toast.LENGTH_SHORT).show();
                finish();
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
        com.fyporbit.app.ui.notice.NoticeWorker.cancel(this);
        locator.authRepository().signOut();
        locator.sessionManager().clear();
        clearDownloadedFiles();
        goToLogin(notice);
    }

    /** Downloaded proposal PDFs belong to the signed-out account: delete them from the cache. */
    private void clearDownloadedFiles() {
        java.io.File[] files = new java.io.File(getCacheDir(), "pdf").listFiles();
        if (files == null) return;
        for (java.io.File f : files) {
            if (!f.delete()) f.deleteOnExit();
        }
    }

    private void goToLogin(@Nullable String notice) {
        Bundle extras = new Bundle();
        if (notice != null) extras.putString(EXTRA_NOTICE, notice);
        // fresh task with the launch screen kept underneath as its root (see WelcomeActivity)
        startActivity(com.fyporbit.app.ui.auth.WelcomeActivity.route(this, LoginActivity.class, extras));
        finish();
    }
}
