package com.fyporbit.app.core;

import android.content.Context;

import com.fyporbit.app.BuildConfig;
import com.fyporbit.app.core.security.Clock;
import com.fyporbit.app.core.security.LoginAttemptLimiter;
import com.fyporbit.app.core.security.PrefsAttemptStore;
import com.fyporbit.app.core.security.SessionGuard;
import com.fyporbit.app.data.repository.AllocationRepository;
import com.fyporbit.app.data.repository.ArchiveRepository;
import com.fyporbit.app.data.repository.DefenseRepository;
import com.fyporbit.app.data.repository.FirestoreDefenseRepository;
import com.fyporbit.app.data.repository.FirestoreArchiveRepository;
import com.fyporbit.app.data.repository.AuthRepository;
import com.fyporbit.app.data.repository.FirestoreAllocationRepository;
import com.fyporbit.app.data.repository.FirestoreGroupRepository;
import com.fyporbit.app.data.repository.FirestoreProposalRepository;
import com.fyporbit.app.data.repository.GroupRepository;
import com.fyporbit.app.data.repository.ProposalRepository;
import com.fyporbit.app.data.repository.FirebaseAuthRepository;
import com.fyporbit.app.data.repository.FirestoreUserRepository;
import com.fyporbit.app.data.repository.UserRepository;
import com.fyporbit.app.data.repository.FirestoreWorkspaceRepository;
import com.fyporbit.app.data.repository.WorkspaceRepository;
import com.fyporbit.app.data.repository.CommunicationRepository;
import com.fyporbit.app.data.repository.FirestoreCommunicationRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;

/**
 * Singleton that builds and shares app-wide objects in one place, so Activities never
 * create Firebase clients themselves. Tests can swap in fakes with {@link #overrideAuth}.
 */
public final class ServiceLocator {

    private static volatile ServiceLocator instance;

    private final SessionManager sessionManager = new SessionManager();
    private final SessionGuard sessionGuard;
    private final LoginAttemptLimiter loginLimiter;
    /** Shared across screens so a repeated scan on any screen is caught (synchronization lab topic). */
    private final com.fyporbit.app.core.concurrent.AttendanceRegister attendanceRegister =
            new com.fyporbit.app.core.concurrent.AttendanceRegister();
    private AuthRepository authRepository;
    private UserRepository userRepository;
    private GroupRepository groupRepository;
    private ProposalRepository proposalRepository;
    private AllocationRepository allocationRepository;
    private WorkspaceRepository workspaceRepository;
    private CommunicationRepository communicationRepository;
    private ArchiveRepository archiveRepository;
    private DefenseRepository defenseRepository;
    private com.fyporbit.app.data.repository.SupportRepository supportRepository;
    private com.fyporbit.app.data.repository.NoticeRepository noticeRepository;

    public synchronized com.fyporbit.app.data.repository.NoticeRepository noticeRepository() {
        if (noticeRepository == null) {
            noticeRepository = new com.fyporbit.app.data.repository.FirestoreNoticeRepository(FirebaseFirestore.getInstance());
        }
        return noticeRepository;
    }

    private ServiceLocator(Context appContext) {
        sessionGuard = new SessionGuard(Clock.SYSTEM, BuildConfig.INACTIVITY_TIMEOUT_MS);
        loginLimiter = new LoginAttemptLimiter(new PrefsAttemptStore(appContext), Clock.SYSTEM,
                BuildConfig.MAX_LOGIN_ATTEMPTS);
    }

    public static ServiceLocator get(Context context) {
        if (instance == null) {
            synchronized (ServiceLocator.class) {
                if (instance == null) instance = new ServiceLocator(context.getApplicationContext());
            }
        }
        return instance;
    }

    public synchronized AuthRepository authRepository() {
        if (authRepository == null) {
            authRepository = new FirebaseAuthRepository(FirebaseAuth.getInstance(), userRepository());
        }
        return authRepository;
    }

    public synchronized UserRepository userRepository() {
        if (userRepository == null) userRepository = new FirestoreUserRepository(FirebaseFirestore.getInstance());
        return userRepository;
    }

    public synchronized GroupRepository groupRepository() {
        if (groupRepository == null) groupRepository = new FirestoreGroupRepository(FirebaseFirestore.getInstance());
        return groupRepository;
    }

    public synchronized ProposalRepository proposalRepository() {
        if (proposalRepository == null) {
            proposalRepository = new FirestoreProposalRepository(FirebaseFirestore.getInstance(), FirebaseStorage.getInstance());
        }
        return proposalRepository;
    }

    public synchronized AllocationRepository allocationRepository() {
        if (allocationRepository == null) {
            allocationRepository = new FirestoreAllocationRepository(FirebaseFirestore.getInstance());
        }
        return allocationRepository;
    }

    public synchronized WorkspaceRepository workspaceRepository() {
        if (workspaceRepository == null) {
            workspaceRepository = new FirestoreWorkspaceRepository(FirebaseFirestore.getInstance(), FirebaseStorage.getInstance());
        }
        return workspaceRepository;
    }

    public synchronized CommunicationRepository communicationRepository() {
        if (communicationRepository == null) {
            communicationRepository = new FirestoreCommunicationRepository(FirebaseFirestore.getInstance());
        }
        return communicationRepository;
    }

    public synchronized ArchiveRepository archiveRepository() {
        if (archiveRepository == null) {
            archiveRepository = new FirestoreArchiveRepository(FirebaseFirestore.getInstance());
        }
        return archiveRepository;
    }

    public synchronized com.fyporbit.app.data.repository.SupportRepository supportRepository() {
        if (supportRepository == null) {
            supportRepository = new com.fyporbit.app.data.repository.FirestoreSupportRepository(FirebaseFirestore.getInstance());
        }
        return supportRepository;
    }

    public synchronized DefenseRepository defenseRepository() {
        if (defenseRepository == null) {
            defenseRepository = new FirestoreDefenseRepository(FirebaseFirestore.getInstance());
        }
        return defenseRepository;
    }

    public com.fyporbit.app.core.concurrent.AttendanceRegister attendanceRegister() {
        return attendanceRegister;
    }

    public SessionManager sessionManager() {
        return sessionManager;
    }

    public SessionGuard sessionGuard() {
        return sessionGuard;
    }

    public LoginAttemptLimiter loginLimiter() {
        return loginLimiter;
    }

    /** For instrumentation tests only. */
    public synchronized void overrideAuth(AuthRepository fake) {
        authRepository = fake;
    }
}
