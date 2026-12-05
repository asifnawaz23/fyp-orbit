package com.fyporbit.app.core.security;

/**
 * Signs the user out after a period of inactivity, so an unlocked phone left on a desk
 * does not keep a committee or coordinator session open.
 */
public class SessionGuard {

    private final Clock clock;
    private final long timeoutMillis;
    private long lastActiveAt;

    public SessionGuard(Clock clock, long timeoutMillis) {
        this.clock = clock;
        this.timeoutMillis = timeoutMillis;
        this.lastActiveAt = clock.nowMillis();
    }

    /** Call on every touch or when a screen comes to the foreground. */
    public void touch() {
        lastActiveAt = clock.nowMillis();
    }

    public boolean isExpired() {
        return clock.nowMillis() - lastActiveAt >= timeoutMillis;
    }
}
