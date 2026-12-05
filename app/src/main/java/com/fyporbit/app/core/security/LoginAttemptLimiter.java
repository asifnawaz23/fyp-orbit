package com.fyporbit.app.core.security;

/**
 * Slows down password guessing on this device. After {@code maxAttempts} wrong passwords the form
 * locks for 30 s, then 60 s, 120 s ... (exponential backoff, capped at 15 minutes).
 *
 * This is a client-side layer only. Firebase Authentication also throttles on the server
 * (TOO_MANY_REQUESTS), which is the real protection because a hacker can skip the app.
 */
public class LoginAttemptLimiter {

    static final long BASE_LOCK_MS = 30_000L;
    static final long MAX_LOCK_MS = 15 * 60_000L;

    private final AttemptStore store;
    private final Clock clock;
    private final int maxAttempts;

    public LoginAttemptLimiter(AttemptStore store, Clock clock, int maxAttempts) {
        this.store = store;
        this.clock = clock;
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    public boolean isLocked() {
        return remainingLockMillis() > 0;
    }

    public long remainingLockMillis() {
        return Math.max(0, store.getLockedUntil() - clock.nowMillis());
    }

    /** Attempts left before the next lock. */
    public int attemptsLeft() {
        return Math.max(0, maxAttempts - store.getFailures());
    }

    /** Call after a wrong password. Returns true if this failure started a lock. */
    public boolean recordFailure() {
        int failures = store.getFailures() + 1;
        int lockCount = store.getLockCount();
        long lockedUntil = store.getLockedUntil();
        boolean locked = false;
        if (failures >= maxAttempts) {
            long lockMs = Math.min(MAX_LOCK_MS, BASE_LOCK_MS << Math.min(lockCount, 10));
            lockedUntil = clock.nowMillis() + lockMs;
            lockCount++;
            failures = 0;
            locked = true;
        }
        store.save(failures, lockCount, lockedUntil);
        return locked;
    }

    /** Call after a successful sign-in: forget previous failures. */
    public void recordSuccess() {
        store.save(0, 0, 0L);
    }
}
