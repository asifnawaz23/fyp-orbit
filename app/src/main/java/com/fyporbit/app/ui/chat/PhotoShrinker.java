package com.fyporbit.app.ui.chat;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Makes a chat photo small enough to live in a Firestore document (free plan, no Storage). */
final class PhotoShrinker {

    static final int MAX_SIDE = 1280;
    static final int MAX_BYTES = 250 * 1024;

    private PhotoShrinker() {
    }

    @Nullable
    static byte[] shrink(ContentResolver cr, Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = cr.openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int side = Math.max(bounds.outWidth, bounds.outHeight);
            if (side <= 0) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 1;
            while (side / (opts.inSampleSize * 2) >= MAX_SIDE) opts.inSampleSize *= 2;
            Bitmap bmp;
            try (InputStream in = cr.openInputStream(uri)) {
                bmp = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bmp == null) return null;
            int longSide = Math.max(bmp.getWidth(), bmp.getHeight());
            if (longSide > MAX_SIDE) {
                float k = MAX_SIDE / (float) longSide;
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * k), Math.round(bmp.getHeight() * k), true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            for (int quality = 85; quality >= 35; quality -= 10) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, out);
                if (out.size() <= MAX_BYTES) return out.toByteArray();
            }
            return null;   // too detailed even at low quality
        } catch (Exception e) {
            return null;
        }
    }
}
