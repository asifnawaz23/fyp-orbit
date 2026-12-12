package com.fyporbit.app.ui.proposal;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.ProposalDraft;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Keeps an unsent proposal on this phone while it is being written, so a back press, a call or a
 * killed app never loses a long description. One draft per group and revision; cleared on submit.
 */
final class DraftStore {

    private final SharedPreferences prefs;

    DraftStore(Context c) {
        prefs = c.getSharedPreferences("proposal_drafts", Context.MODE_PRIVATE);
    }

    private static String key(String uid, String gid, int revision) {
        return uid + "_" + gid + "_" + revision;
    }

    void save(String uid, String gid, int revision, String title, String domain, String description,
              String objectives, String technologies) {
        if ((title + description + objectives + technologies).trim().isEmpty()) {
            clear(uid, gid, revision);
            return;
        }
        JSONObject o = new JSONObject();
        try {
            o.put("title", title).put("domain", domain).put("description", description)
                    .put("objectives", objectives).put("technologies", technologies)
                    .put("savedAt", System.currentTimeMillis());
        } catch (JSONException ignored) {
            return;
        }
        prefs.edit().putString(key(uid, gid, revision), o.toString()).apply();
    }

    /** {title, domain, description, objectives, technologies} or null. */
    @Nullable
    String[] load(String uid, String gid, int revision) {
        String raw = prefs.getString(key(uid, gid, revision), null);
        if (raw == null) return null;
        try {
            JSONObject o = new JSONObject(raw);
            return new String[]{o.optString("title"), o.optString("domain"), o.optString("description"),
                    o.optString("objectives"), o.optString("technologies")};
        } catch (JSONException e) {
            clear(uid, gid, revision);
            return null;
        }
    }

    void clear(String uid, String gid, int revision) {
        prefs.edit().remove(key(uid, gid, revision)).apply();
    }

    static boolean isEmpty(@Nullable ProposalDraft d) {
        return d == null;
    }
}
