package com.fyporbit.app.core.concurrent;

/**
 * LAB TOPIC — Thread start(), sleep() and stop.
 *
 * A worker thread that does one small job every {@code intervalMillis}: run() loops, calls
 * {@link #tick()}, then {@code Thread.sleep()}. Used by the meeting countdown and the QR rotator.
 *
 * Why not Thread.stop()? It is deprecated because it kills a thread at any point, even in the middle
 * of updating shared data, leaving objects half-changed and releasing locks unexpectedly. The safe,
 * cooperative way (used here) is: a {@code volatile} running flag that the loop checks, plus
 * {@code interrupt()} to wake the thread immediately if it is sleeping.
 *
 * Template Method pattern: subclasses only implement {@link #tick()}.
 */
public abstract class PeriodicWorker extends Thread {

    private final long intervalMillis;
    /** volatile: a change made by the UI thread is immediately visible to this worker thread. */
    private volatile boolean running = true;

    protected PeriodicWorker(String name, long intervalMillis) {
        super(name);
        this.intervalMillis = intervalMillis;
        setDaemon(true); // never keeps the app process alive on its own
    }

    /** One unit of work; called on this worker thread. */
    protected abstract void tick();

    @Override
    public final void run() {
        try {
            while (running && !isInterrupted()) {
                tick();
                Thread.sleep(intervalMillis);       // TIMED_WAITING: gives the CPU to other threads
            }
        } catch (InterruptedException e) {
            // stopWorker() woke us up while sleeping: fall through and finish cleanly.
            Thread.currentThread().interrupt();
        } finally {
            onStopped();
        }
    }

    /** Safe replacement for Thread.stop(): ask the loop to end, and wake it if it is sleeping. */
    public void stopWorker() {
        running = false;
        interrupt();
    }

    public boolean isRunning() {
        return running && isAlive();
    }

    /** Optional clean-up hook, runs on the worker thread as it ends. */
    protected void onStopped() {
    }
}
