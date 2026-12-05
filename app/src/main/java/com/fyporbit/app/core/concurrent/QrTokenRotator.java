package com.fyporbit.app.core.concurrent;

import java.security.SecureRandom;

/**
 * LAB TOPIC — a background thread with sleep() that keeps a security token fresh.
 * While the supervisor shows the attendance QR, this thread makes a new random token every
 * {@code intervalMillis} (30 s). The listener saves it to the meeting with an expiry, so a photo of
 * an old QR sent to a friend stops working within seconds.
 */
public class QrTokenRotator extends PeriodicWorker {

    public interface Listener {
        /** Called on the rotator thread with a fresh token. */
        void onNewToken(String token);
    }

    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Listener listener;

    public QrTokenRotator(long intervalMillis, Listener listener) {
        super("qr-token-rotator", intervalMillis);
        this.listener = listener;
    }

    @Override
    protected void tick() {
        listener.onNewToken(newToken());
    }

    /** 20 random characters (~113 bits): not guessable. */
    public static String newToken() {
        StringBuilder sb = new StringBuilder(20);
        for (int i = 0; i < 20; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
