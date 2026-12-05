package com.fyporbit.app.core.concurrent;

import com.fyporbit.app.core.security.Clock;

import java.util.Locale;

/**
 * LAB TOPIC — Thread start / sleep / stop in a real feature.
 * Every second this thread recomputes "Starts in 00:14:59" / "Live now" / "Ended" for a meeting and
 * hands the text to a listener (the screen posts it to the UI thread). Started in onStart(),
 * stopped in onStop() so no thread keeps running when the screen is hidden.
 */
public class MeetingCountdown extends PeriodicWorker {

    /** Receives the new label on the countdown thread. */
    public interface Listener {
        void onTick(String label);
    }

    private final long startsAtMillis;
    private final long endsAtMillis;
    private final Clock clock;
    private final Listener listener;

    public MeetingCountdown(long startsAtMillis, long durationMillis, Clock clock, long intervalMillis,
                            Listener listener) {
        super("meeting-countdown", intervalMillis);
        this.startsAtMillis = startsAtMillis;
        this.endsAtMillis = startsAtMillis + durationMillis;
        this.clock = clock;
        this.listener = listener;
    }

    @Override
    protected void tick() {
        listener.onTick(label(clock.nowMillis(), startsAtMillis, endsAtMillis));
    }

    /** Pure function, unit tested: what to show at time {@code now}. */
    public static String label(long now, long startsAt, long endsAt) {
        if (now >= endsAt) return "Ended";
        if (now >= startsAt) return "Live now";
        long s = (startsAt - now + 999) / 1000; // round up so "00:00:01" shows until the start
        long days = s / 86_400;
        long h = (s % 86_400) / 3600;
        long m = (s % 3600) / 60;
        long sec = s % 60;
        String hms = String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, sec);
        return days > 0 ? "Starts in " + days + "d " + hms : "Starts in " + hms;
    }
}
