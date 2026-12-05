package com.fyporbit.app.core.concurrent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * LAB TOPIC — Inter-thread communication (wait / notifyAll), producer–consumer.
 *
 * Producer: the UI thread calls {@link #enqueue} when the user taps Send (returns immediately, so the
 * screen never freezes).
 * Consumer: one "chat-outbox" thread takes messages one by one and delivers them IN ORDER.
 *
 *  - Queue empty → the consumer calls {@code wait()}: it sleeps without using CPU until a producer
 *    calls {@code notifyAll()}.
 *  - Queue full (bounded buffer) → the producer waits until the consumer removes one.
 *  - Delivery fails (no internet) → the consumer keeps the message at the head and retries with
 *    exponential back-off using {@code Thread.sleep()}, so order is never broken.
 *  - {@link #stop()} sets a volatile flag, interrupts the thread and notifies waiters (safe stop).
 *
 * Every wait() is inside a {@code while} loop (not if) because a thread can wake up spuriously or
 * find that another thread already took the item.
 */
public class ChatOutbox {

    /** One message waiting to be delivered. Immutable. */
    public static final class Outgoing {
        public final long seq;
        public final String clientId;
        public final String text;

        Outgoing(long seq, String clientId, String text) {
            this.seq = seq;
            this.clientId = clientId;
            this.text = text;
        }
    }

    /** Delivers one message; blocks the outbox thread until done. true = delivered. */
    public interface Sender {
        boolean send(Outgoing message) throws InterruptedException;
    }

    /** Status callbacks, called on the outbox thread. */
    public interface Listener {
        void onPendingChanged(int pending);

        void onDelivered(Outgoing message);

        void onRetrying(Outgoing message, int attempt, long waitMillis);
    }

    private final Deque<Outgoing> queue = new ArrayDeque<>();   // guarded by "this"
    private final int capacity;
    private final Sender sender;
    private final Listener listener;
    private final long baseBackoffMillis;
    private final long maxBackoffMillis;
    /** Concurrency: a lock-free counter gives every message a unique, increasing sequence number. */
    private final AtomicLong sequence = new AtomicLong();
    private volatile boolean running;
    private Thread worker;

    public ChatOutbox(int capacity, Sender sender, Listener listener, long baseBackoffMillis, long maxBackoffMillis) {
        this.capacity = capacity;
        this.sender = sender;
        this.listener = listener;
        this.baseBackoffMillis = baseBackoffMillis;
        this.maxBackoffMillis = maxBackoffMillis;
    }

    /** Thread.start(): creates the consumer thread. */
    public synchronized void start() {
        if (running) return;
        running = true;
        worker = new Thread(this::deliverLoop, "chat-outbox");
        worker.setDaemon(true);
        worker.start();
    }

    /** Safe stop: flag + interrupt + notifyAll so a waiting or sleeping consumer exits promptly. */
    public void stop() {
        running = false;
        Thread w;
        synchronized (this) {
            w = worker;
            notifyAll();
        }
        if (w != null) w.interrupt();
    }

    /** Waits (up to {@code millis}) for the consumer thread to finish — used by tests and onCleared. */
    public void awaitStopped(long millis) throws InterruptedException {
        Thread w;
        synchronized (this) {
            w = worker;
        }
        if (w != null) w.join(millis);
    }

    public boolean isAlive() {
        Thread w;
        synchronized (this) {
            w = worker;
        }
        return w != null && w.isAlive();
    }

    /** PRODUCER: add a message. Blocks only if the bounded buffer is full. */
    public Outgoing enqueue(String clientId, String text) throws InterruptedException {
        Outgoing m;
        int pending;
        synchronized (this) {
            while (queue.size() >= capacity && running) {
                wait();                                    // buffer full: wait for the consumer
            }
            if (!running) throw new IllegalStateException("Outbox is stopped");
            m = new Outgoing(sequence.incrementAndGet(), clientId, text);
            queue.addLast(m);
            pending = queue.size();
            notifyAll();                                   // wake the consumer
        }
        listener.onPendingChanged(pending);
        return m;
    }

    public synchronized int pending() {
        return queue.size();
    }

    /** CONSUMER: peek the oldest message, waiting while there is none. null = stopping. */
    private synchronized Outgoing nextOrWait() throws InterruptedException {
        while (queue.isEmpty() && running) {
            wait();                                        // nothing to send: sleep until notified
        }
        return running ? queue.peekFirst() : null;
    }

    private void deliverLoop() {
        try {
            while (running) {
                Outgoing m = nextOrWait();
                if (m == null) break;
                int attempt = 0;
                while (running && !sender.send(m)) {      // keep order: never skip a failed message
                    attempt++;
                    long backoff = Math.min(maxBackoffMillis, baseBackoffMillis << Math.min(attempt - 1, 6));
                    listener.onRetrying(m, attempt, backoff);
                    Thread.sleep(backoff);
                }
                if (!running) break;
                int pending;
                synchronized (this) {
                    queue.pollFirst();
                    pending = queue.size();
                    notifyAll();                           // wake a producer waiting for space
                }
                listener.onDelivered(m);
                listener.onPendingChanged(pending);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();            // stop() interrupted us: exit
        }
    }
}
