package com.fyporbit.app.data.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What the committee sees when choosing a supervisor: identity + expertise + live load. */
public final class SupervisorOption {

    private final String uid;
    private final String name;
    private final List<String> expertise;
    private final boolean available;
    private final SupervisorLoad load;

    public SupervisorOption(String uid, String name, List<String> expertise, boolean available, SupervisorLoad load) {
        this.uid = uid;
        this.name = name;
        this.expertise = new ArrayList<>(expertise);
        this.available = available;
        this.load = load;
    }

    public String getUid() {
        return uid;
    }

    public String getName() {
        return name;
    }

    public List<String> getExpertise() {
        return Collections.unmodifiableList(expertise);
    }

    public boolean isAvailable() {
        return available;
    }

    public SupervisorLoad getLoad() {
        return load;
    }

    /** Selectable only when available and below the cap. */
    public boolean canTakeGroup() {
        return available && load.hasCapacity();
    }

    public String describe() {
        String exp = expertise.isEmpty() ? "No expertise listed" : String.join(", ", expertise);
        String state = !available ? "unavailable" : load.hasCapacity() ? load.freeSlots() + " free" : "full";
        return name + "  ·  " + load.describe() + " (" + state + ")\n" + exp;
    }
}
