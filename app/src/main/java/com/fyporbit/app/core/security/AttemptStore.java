package com.fyporbit.app.core.security;

/**
 * Where the login limiter keeps its counters. The app uses SharedPreferences
 * (survives app restart); tests use the in-memory version.
 */
public interface AttemptStore {
    int getFailures();

    int getLockCount();

    long getLockedUntil();

    void save(int failures, int lockCount, long lockedUntil);

    /** Simple in-memory store, used by unit tests. */
    class InMemory implements AttemptStore {
        private int failures;
        private int lockCount;
        private long lockedUntil;

        @Override
        public int getFailures() {
            return failures;
        }

        @Override
        public int getLockCount() {
            return lockCount;
        }

        @Override
        public long getLockedUntil() {
            return lockedUntil;
        }

        @Override
        public void save(int failures, int lockCount, long lockedUntil) {
            this.failures = failures;
            this.lockCount = lockCount;
            this.lockedUntil = lockedUntil;
        }
    }
}
