package com.fyporbit.app.ui.common;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.provider.CalendarContract;
import android.widget.Toast;

import com.fyporbit.app.R;

/**
 * Hands a meeting or deadline to the phone's own calendar app (free, no calendar permission:
 * the user confirms the event in their calendar).
 */
public final class CalendarExport {

    private CalendarExport() {
    }

    public static void event(Context c, String title, String details, long startMillis, long endMillis) {
        Intent i = new Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                .putExtra(CalendarContract.Events.TITLE, title)
                .putExtra(CalendarContract.Events.DESCRIPTION, details);
        try {
            c.startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(c, R.string.no_calendar_app, Toast.LENGTH_SHORT).show();
        }
    }

    /** A deadline as a 30-minute reminder ending at the due time. */
    public static void deadline(Context c, String title, long dueMillis) {
        event(c, "Due: " + title, "FYP Orbit task", dueMillis - 30 * 60_000L, dueMillis);
    }
}
