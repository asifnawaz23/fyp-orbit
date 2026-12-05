package com.fyporbit.app.core.security;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SessionGuardTest {

    private long now = 0L;

    @Test
    public void expiresOnlyAfterTimeoutWithoutActivity() {
        SessionGuard guard = new SessionGuard(() -> now, 1000L);
        now = 999L;
        assertFalse(guard.isExpired());
        guard.touch();
        now = 1998L;
        assertFalse(guard.isExpired());
        now = 1999L;
        assertTrue(guard.isExpired());
    }
}
