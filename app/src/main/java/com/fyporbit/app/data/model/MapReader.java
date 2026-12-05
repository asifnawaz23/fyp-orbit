package com.fyporbit.app.data.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Type-safe reading of a Firestore document map, so model parsing can be unit tested with plain
 * maps. Timestamps may be com.google.firebase.Timestamp (Firestore), java.util.Date or Long (tests).
 */
final class MapReader {

    private final Map<String, Object> data;

    MapReader(@Nullable Map<String, Object> data) {
        this.data = data == null ? new HashMap<>() : data;
    }

    String string(String key, String fallback) {
        Object v = data.get(key);
        return v instanceof String ? (String) v : fallback;
    }

    @Nullable
    String stringOrNull(String key) {
        Object v = data.get(key);
        return v instanceof String ? (String) v : null;
    }

    int integer(String key, int fallback) {
        Object v = data.get(key);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }

    long longValue(String key, long fallback) {
        Object v = data.get(key);
        return v instanceof Number ? ((Number) v).longValue() : fallback;
    }

    List<String> stringList(String key) {
        List<String> out = new ArrayList<>();
        Object v = data.get(key);
        if (v instanceof List) {
            for (Object o : (List<?>) v) if (o instanceof String) out.add((String) o);
        }
        return out;
    }

    Map<String, String> stringMap(String key) {
        Map<String, String> out = new HashMap<>();
        Object v = data.get(key);
        if (v instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (e.getKey() instanceof String && e.getValue() instanceof String) {
                    out.put((String) e.getKey(), (String) e.getValue());
                }
            }
        }
        return out;
    }

    /** Milliseconds since epoch, or 0 when the server timestamp has not arrived yet. */
    long millis(String key) {
        Object v = data.get(key);
        if (v instanceof Date) return ((Date) v).getTime();
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof com.google.firebase.Timestamp) return ((com.google.firebase.Timestamp) v).toDate().getTime();
        return 0L;
    }
}
