package com.fyporbit.app.ui.common;

import androidx.annotation.ColorRes;
import androidx.annotation.Nullable;

/** One row in a RecordListActivity: title, two lines of detail and a coloured status badge. */
public final class RecordItem {

    public final String id;
    public final String title;
    public final String subtitle;
    public final String meta;
    public final String status;
    @ColorRes public final int statusColor;
    @Nullable public final String actionLabel;
    public final boolean actionEnabled;

    public RecordItem(String id, String title, String subtitle, String meta, String status,
                      @ColorRes int statusColor, @Nullable String actionLabel, boolean actionEnabled) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.meta = meta;
        this.status = status;
        this.statusColor = statusColor;
        this.actionLabel = actionLabel;
        this.actionEnabled = actionEnabled;
    }
}
