package com.fyporbit.app.core.concurrent;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * LAB TOPIC — Concurrency with a thread pool (ExecutorService).
 *
 * Creating a new Thread for every small job is slow and unbounded. A fixed pool of 2 reusable worker
 * threads runs CPU work (e.g. drawing a QR code bitmap) off the UI thread; {@link #main()} posts the
 * result back to the UI thread, which is the only thread allowed to touch views.
 * Singleton with double-checked locking (volatile) so all screens share one pool.
 */
public final class AppExecutors {

    private static volatile AppExecutors instance;

    private final ExecutorService io;
    private final Executor main;

    private AppExecutors() {
        AtomicInteger n = new AtomicInteger();          // thread-safe counter for readable thread names
        ThreadFactory factory = r -> {
            Thread t = new Thread(r, "fyp-worker-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        io = Executors.newFixedThreadPool(2, factory);
        Handler handler = new Handler(Looper.getMainLooper());
        main = handler::post;
    }

    public static AppExecutors get() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) instance = new AppExecutors();
            }
        }
        return instance;
    }

    /** Background pool for CPU / blocking work. */
    public ExecutorService io() {
        return io;
    }

    /** Runs on the Android UI thread. */
    public Executor main() {
        return main;
    }
}
