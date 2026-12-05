package com.fyporbit.app.core.security;

/** Time source. Injected so tests can move time forward without waiting. */
public interface Clock {
    long nowMillis();

    Clock SYSTEM = System::currentTimeMillis;
}
