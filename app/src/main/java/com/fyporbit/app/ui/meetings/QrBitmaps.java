package com.fyporbit.app.ui.meetings;

import android.graphics.Bitmap;
import android.util.LruCache;

import androidx.annotation.Nullable;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/**
 * Draws QR codes for attendance. LAB TOPIC — Code optimisation:
 *  1. Pixels are written into one int[] and copied with a single setPixels() call, instead of
 *     ~60,000 separate setPixel() calls (each of which does bounds checks and locking).
 *  2. Generated bitmaps are kept in an LruCache keyed by content, so re-showing the same token
 *     (e.g. after rotating the screen) costs nothing. The cache evicts the least-recently-used entry.
 *  3. Callers run this on the AppExecutors pool, never on the UI thread.
 */
public final class QrBitmaps {

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };

    private QrBitmaps() {
    }

    @Nullable
    public static Bitmap render(String content, int sizePx, int dark, int light) {
        String key = content + "@" + sizePx + ":" + dark + ":" + light;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix m = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints);
            int w = m.getWidth();
            int h = m.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                int row = y * w;
                for (int x = 0; x < w; x++) pixels[row + x] = m.get(x, y) ? dark : light;
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bmp.setPixels(pixels, 0, w, 0, 0, w, h);        // one bulk copy
            CACHE.put(key, bmp);
            return bmp;
        } catch (WriterException | IllegalArgumentException e) {
            return null;
        }
    }
}
