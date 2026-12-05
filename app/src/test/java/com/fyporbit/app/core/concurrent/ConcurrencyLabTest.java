package com.fyporbit.app.core.concurrent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Java lab concepts proven with REAL threads: synchronization, start/sleep/stop,
 * inter-thread communication (wait/notifyAll) and java.util.concurrent tools.
 */
public class ConcurrencyLabTest {

    // ---------------- Synchronization ----------------

    @Test
    public void synchronizedRegister_64ThreadsScanSameQr_exactlyOneCheckIn() throws Exception {
        AttendanceRegister register = new AttendanceRegister();
        int threads = 64;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);           // release all threads at once
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                startGate.await();
                return register.tryMark("meeting-1", "student-a");
            }));
        }
        startGate.countDown();
        int winners = 0;
        for (Future<Boolean> f : results) if (f.get(5, TimeUnit.SECONDS)) winners++;
        pool.shutdown();
        assertEquals(1, winners);
        assertEquals(threads - 1, register.getDuplicateScans());
    }

    @Test
    public void synchronizedRegister_differentStudentsAllCheckIn() throws Exception {
        AttendanceRegister register = new AttendanceRegister();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Callable<Boolean>> jobs = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            String uid = "student-" + i;
            jobs.add(() -> register.tryMark("meeting-1", uid));
        }
        int ok = 0;
        for (Future<Boolean> f : pool.invokeAll(jobs)) if (f.get()) ok++;   // ExecutorService.invokeAll
        pool.shutdown();
        assertEquals(40, ok);
        register.forget("meeting-1", "student-3");
        assertTrue(register.tryMark("meeting-1", "student-3")); // retry allowed after a failed check-in
    }

    // ---------------- Thread start / sleep / stop ----------------

    @Test
    public void periodicWorker_startsTicksWithSleepAndStopsSafely() throws Exception {
        AtomicInteger ticks = new AtomicInteger();
        CountDownLatch threeTicks = new CountDownLatch(3);
        PeriodicWorker worker = new PeriodicWorker("test-worker", 20) {
            @Override
            protected void tick() {
                ticks.incrementAndGet();
                threeTicks.countDown();
            }
        };
        assertEquals(Thread.State.NEW, worker.getState());
        worker.start();                                            // start(): NEW → RUNNABLE
        assertTrue("ticked 3 times", threeTicks.await(2, TimeUnit.SECONDS));
        worker.stopWorker();                                       // safe stop: flag + interrupt
        worker.join(1000);
        assertFalse(worker.isAlive());
        assertEquals(Thread.State.TERMINATED, worker.getState());
        int after = ticks.get();
        Thread.sleep(80);
        assertEquals("no ticks after stop", after, ticks.get());
    }

    @Test
    public void stopWakesASleepingWorkerImmediately() throws Exception {
        CountDownLatch firstTick = new CountDownLatch(1);
        PeriodicWorker slow = new PeriodicWorker("slow", 60_000) { // would sleep for a minute
            @Override
            protected void tick() {
                firstTick.countDown();
            }
        };
        slow.start();
        assertTrue(firstTick.await(2, TimeUnit.SECONDS));
        long t0 = System.nanoTime();
        slow.stopWorker();                                         // interrupt() ends the sleep at once
        slow.join(2000);
        assertFalse(slow.isAlive());
        assertTrue("stopped quickly", (System.nanoTime() - t0) < TimeUnit.SECONDS.toNanos(1));
    }

    @Test
    public void meetingCountdownLabels() {
        long start = 10_000_000L;
        long end = start + 3_600_000L;
        assertEquals("Starts in 00:14:59", MeetingCountdown.label(start - 899_000L, start, end));
        assertEquals("Starts in 1d 02:00:00", MeetingCountdown.label(start - 93_600_000L, start, end));
        assertEquals("Live now", MeetingCountdown.label(start, start, end));
        assertEquals("Ended", MeetingCountdown.label(end, start, end));
    }

    @Test
    public void meetingCountdownThreadDeliversLabels() throws Exception {
        List<String> labels = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch two = new CountDownLatch(2);
        MeetingCountdown c = new MeetingCountdown(1_000_000L, 60_000L, () -> 900_000L, 10, label -> {
            labels.add(label);
            two.countDown();
        });
        c.start();
        assertTrue(two.await(2, TimeUnit.SECONDS));
        c.stopWorker();
        c.join(1000);
        assertEquals("Starts in 00:01:40", labels.get(0));
    }

    @Test
    public void qrTokensAreRandomAndRotate() throws Exception {
        ConcurrentHashMap<String, Boolean> seen = new ConcurrentHashMap<>(); // thread-safe map
        CountDownLatch five = new CountDownLatch(5);
        QrTokenRotator rotator = new QrTokenRotator(5, token -> {
            seen.put(token, true);
            five.countDown();
        });
        rotator.start();
        assertTrue(five.await(2, TimeUnit.SECONDS));
        rotator.stopWorker();
        rotator.join(1000);
        assertTrue(seen.size() >= 5);
        for (String t : seen.keySet()) assertEquals(20, t.length());
    }

    // ---------------- Inter-thread communication (wait / notifyAll) ----------------

    private static final ChatOutbox.Listener QUIET = new ChatOutbox.Listener() {
        @Override
        public void onPendingChanged(int pending) {
        }

        @Override
        public void onDelivered(ChatOutbox.Outgoing message) {
        }

        @Override
        public void onRetrying(ChatOutbox.Outgoing message, int attempt, long waitMillis) {
        }
    };

    @Test
    public void outbox_consumerWaitsWhenEmpty_andIsNotifiedByProducer() throws Exception {
        List<String> sent = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch delivered = new CountDownLatch(1);
        ChatOutbox outbox = new ChatOutbox(10, m -> {
            sent.add(m.text);
            delivered.countDown();
            return true;
        }, QUIET, 5, 50);
        outbox.start();
        Thread.sleep(100);                                        // consumer is now in wait()
        Thread consumer = findThread("chat-outbox");
        assertNotNull(consumer);
        assertEquals(Thread.State.WAITING, consumer.getState());   // waiting, not burning CPU
        outbox.enqueue("c1", "hello");                            // notifyAll wakes it
        assertTrue(delivered.await(2, TimeUnit.SECONDS));
        assertEquals(Collections.singletonList("hello"), sent);
        outbox.stop();
        outbox.awaitStopped(1000);
        assertFalse(outbox.isAlive());
    }

    @Test
    public void outbox_threeProducers_messagesDeliveredInOrderPerProducer() throws Exception {
        List<String> sent = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch all = new CountDownLatch(90);
        ChatOutbox outbox = new ChatOutbox(5, m -> {           // small buffer: producers must wait too
            sent.add(m.text);
            all.countDown();
            return true;
        }, QUIET, 5, 50);
        outbox.start();
        Thread[] producers = new Thread[3];
        for (int p = 0; p < 3; p++) {
            final int id = p;
            producers[p] = new Thread(() -> {
                try {
                    for (int i = 0; i < 30; i++) outbox.enqueue("p" + id + "-" + i, "P" + id + ":" + i);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
            producers[p].start();
        }
        for (Thread t : producers) t.join(5000);
        assertTrue(all.await(5, TimeUnit.SECONDS));
        outbox.stop();
        assertEquals(90, sent.size());
        for (int p = 0; p < 3; p++) {                            // each producer's messages stay in order
            int last = -1;
            for (String s : sent) {
                if (s.startsWith("P" + p + ":")) {
                    int n = Integer.parseInt(s.substring(3));
                    assertTrue(n > last);
                    last = n;
                }
            }
        }
    }

    @Test
    public void outbox_retriesAFailedMessage_withoutBreakingOrder() throws Exception {
        List<String> sent = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger failuresLeft = new AtomicInteger(3);     // "no internet" for the first 3 tries
        AtomicInteger retries = new AtomicInteger();
        CountDownLatch both = new CountDownLatch(2);
        ChatOutbox outbox = new ChatOutbox(10, m -> {
            if (failuresLeft.getAndDecrement() > 0) return false;
            sent.add(m.text);
            both.countDown();
            return true;
        }, new ChatOutbox.Listener() {
            @Override
            public void onPendingChanged(int pending) {
            }

            @Override
            public void onDelivered(ChatOutbox.Outgoing message) {
            }

            @Override
            public void onRetrying(ChatOutbox.Outgoing message, int attempt, long waitMillis) {
                retries.incrementAndGet();
            }
        }, 5, 20);
        outbox.start();
        outbox.enqueue("a", "first");
        outbox.enqueue("b", "second");
        assertTrue(both.await(3, TimeUnit.SECONDS));
        outbox.stop();
        assertEquals(3, retries.get());
        assertEquals(java.util.Arrays.asList("first", "second"), sent);
    }

    @Test
    public void outbox_stopUnblocksAndRefusesNewMessages() throws Exception {
        ChatOutbox outbox = new ChatOutbox(10, m -> true, QUIET, 5, 50);
        outbox.start();
        outbox.stop();
        outbox.awaitStopped(1000);
        assertFalse(outbox.isAlive());
        try {
            outbox.enqueue("x", "late");
            throw new AssertionError("expected IllegalStateException");
        } catch (IllegalStateException expected) {
            assertEquals(0, outbox.pending());
        }
    }

    // ---------------- QR payload ----------------

    @Test
    public void qrPayloadRoundTripAndRejectsForeignCodes() {
        QrPayload p = new QrPayload("g7", "m3", "AbC23xyz");
        QrPayload back = QrPayload.parse(p.encode());
        assertNotNull(back);
        assertEquals("m3", back.meetingId);
        assertNull(QrPayload.parse("https://example.com"));
        assertNull(QrPayload.parse("fyporbit:att:g7:m3"));
        assertNull(QrPayload.parse("fyporbit:att:g7:m3:bad token"));
    }

    private static Thread findThread(String name) {
        for (Thread t : Thread.getAllStackTraces().keySet()) if (name.equals(t.getName())) return t;
        return null;
    }
}
