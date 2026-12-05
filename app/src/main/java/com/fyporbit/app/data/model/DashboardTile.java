package com.fyporbit.app.data.model;

import androidx.annotation.DrawableRes;

/**
 * One card on a role dashboard. Immutable value object: once created its fields never change.
 */
public final class DashboardTile {

    private final String title;
    private final String subtitle;
    @DrawableRes
    private final int iconRes;
    /** Phase that delivers this module, e.g. "P2". Shown as a badge until the module exists. */
    private final String arrivesIn;

    public DashboardTile(String title, String subtitle, @DrawableRes int iconRes, String arrivesIn) {
        this.title = title;
        this.subtitle = subtitle;
        this.iconRes = iconRes;
        this.arrivesIn = arrivesIn;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public int getIconRes() {
        return iconRes;
    }

    public String getArrivesIn() {
        return arrivesIn;
    }
}
