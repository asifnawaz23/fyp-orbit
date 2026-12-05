package com.fyporbit.app.core.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class LoginAttemptLimiterTest {

    private long now;
    private AttemptStore store;
    private LoginAttemptLimiter limiter;

    @Before
    public void setUp() {
        now = 1_000_000L;
        store = new AttemptStore.InMemory();
        limiter = new LoginAttemptLimiter(store, () -> now, 5);
    }

    @Test
    public void locksAfterFiveFailures() {
        for (int i = 0; i < 4; i++) assertFalse(limiter.recordFailure());
        assertEquals(1, limiter.attemptsLeft());
        assertTrue(limiter.recordFailure());
        assertTrue(limiter.isLocked());
        assertEquals(LoginAttemptLimiter.BASE_LOCK_MS, limiter.remainingLockMillis());
    }

    @Test
    public void unlocksWhenTimePasses() {
        for (int i = 0; i < 5; i++) limiter.recordFailure();
        now += LoginAttemptLimiter.BASE_LOCK_MS;
        assertFalse(limiter.isLocked());
    }

    @Test
    public void secondLockLastsTwiceAsLong() {
        for (int i = 0; i < 5; i++) limiter.recordFailure();
        now += LoginAttemptLimiter.BASE_LOCK_MS;
        for (int i = 0; i < 5; i++) limiter.recordFailure();
        assertEquals(LoginAttemptLimiter.BASE_LOCK_MS * 2, limiter.remainingLockMillis());
    }

    @Test
    public void lockIsCappedAtFifteenMinutes() {
        for (int round = 0; round < 12; round++) {
            for (int i = 0; i < 5; i++) limiter.recordFailure();
            now += limiter.remainingLockMillis();
        }
        for (int i = 0; i < 5; i++) limiter.recordFailure();
        assertEquals(LoginAttemptLimiter.MAX_LOCK_MS, limiter.remainingLockMillis());
    }

    @Test
    public void successResetsEverything() {
        for (int i = 0; i < 3; i++) limiter.recordFailure();
        limiter.recordSuccess();
        assertEquals(5, limiter.attemptsLeft());
        assertFalse(limiter.isLocked());
        assertEquals(0, store.getLockCount());
    }

    @Test
    public void lockSurvivesANewLimiterOnTheSameStore() {
        for (int i = 0; i < 5; i++) limiter.recordFailure();
        LoginAttemptLimiter afterRestart = new LoginAttemptLimiter(store, () -> now, 5);
        assertTrue(afterRestart.isLocked());
    }
}
