package com.fyporbit.app.data.model;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

/**
 * One card on a role dashboard. Immutable value object: once created its fields never change.
 */
public final class DashboardTile {

    private final Module module;
    private final String title;
    private final String subtitle;
    @DrawableRes
    private final int iconRes;
    /** Phase that delivers this module, e.g. "P3". Null when the module is already available. */
    @Nullable
    private final String arrivesIn;

    public DashboardTile(Module module, String title, String subtitle, @DrawableRes int iconRes,
                         @Nullable String arrivesIn) {
        this.module = module;
        this.title = title;
        this.subtitle = subtitle;
        this.iconRes = iconRes;
        this.arrivesIn = arrivesIn;
    }

    /** Shortcut for a module that is already built. */
    public static DashboardTile ready(Module module, String title, String subtitle, @DrawableRes int iconRes) {
        return new DashboardTile(module, title, subtitle, iconRes, null);
    }

    public Module getModule() {
        return module;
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

    @Nullable
    public String getArrivesIn() {
        return arrivesIn;
    }

    public boolean isAvailable() {
        return arrivesIn == null;
    }
}
