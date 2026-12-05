package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.SupervisorOption;

import java.util.List;

/** Committee assignment of supervisors to approved groups, bounded by each supervisor's cap. */
public interface AllocationRepository {

    /** Live supervisors with their expertise, availability and current load. */
    Subscription observeSupervisorOptions(Callback<List<SupervisorOption>> callback);

    /**
     * Assigns (or reassigns) a group in ONE transaction: group, new load and old load change together.
     * If two committee members race for the last slot, exactly one succeeds; the other gets CAPACITY.
     */
    void assign(String groupId, String supervisorUid, String supervisorName, Callback<Void> callback);
}
