package com.fyporbit.app;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Turns a repository callback into a blocking result for instrumentation tests (test thread only). */
final class Await<T> implements Callback<T> {

    private final CountDownLatch latch = new CountDownLatch(1);
    private final AtomicReference<T> value = new AtomicReference<>();
    private final AtomicReference<AppError> error = new AtomicReference<>();

    @Override
    public void onSuccess(T v) {
        value.set(v);
        latch.countDown();
    }

    @Override
    public void onError(AppError e) {
        error.set(e);
        latch.countDown();
    }

    T get() throws InterruptedException {
        assertTrue("timed out", latch.await(30, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError(error.get().getKind() + ": " + error.get().getMessage());
        return value.get();
    }

    AppError failure() throws InterruptedException {
        assertTrue("timed out", latch.await(30, TimeUnit.SECONDS));
        assertNotNull("expected an error", error.get());
        return error.get();
    }
}
