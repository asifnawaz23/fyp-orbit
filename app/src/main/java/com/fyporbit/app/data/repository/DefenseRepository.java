package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.grading.GradeCalculator;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.User;

import java.util.List;
import java.util.Map;

/** P6: defense schedule, panel marks and published results. */
public interface DefenseRepository {

    /** Coordinator: every defense, soonest first. */
    Subscription observeAllDefenses(Callback<List<Defense>> callback);

    /** Defenses where this staff member sits on the panel. */
    Subscription observeMyPanels(String uid, Callback<List<Defense>> callback);

    /** One group's defense; delivers null when none is scheduled. */
    Subscription observeDefense(String groupId, Callback<Defense> callback);

    /**
     * Books every 30-minute slot of the room and of each panel member and writes the defense, in ONE
     * transaction. If any slot is already taken the whole booking fails with a CONFLICT naming it.
     */
    void schedule(User coordinator, Defense defense, Callback<Void> callback);

    /** Removes the defense and frees its bookings (used to reschedule). */
    void cancel(Defense defense, Callback<Void> callback);

    /** Panel marks: panel member uid → (criterion key → points). Empty map when nothing is saved yet. */
    Subscription observeGradeSheet(String groupId, Callback<Map<String, Map<String, Integer>>> callback);

    /** Saves ONLY this panel member's own marks (rules refuse anyone else's entry). */
    void savePanelMarks(String groupId, String panelUid, Map<String, Integer> marks, Callback<Void> callback);

    /** Supervisor grades a completed milestone out of 10. */
    void gradeMilestone(String groupId, String milestoneId, int score, Callback<Void> callback);

    /** Published result of a group; delivers null while unpublished. */
    Subscription observeResult(String groupId, Callback<PublishedResult> callback);

    /** Coordinator: every published result (analytics, results PDF). */
    Subscription observeAllResults(Callback<List<PublishedResult>> callback);

    /** Coordinator publishes the computed breakdown as results/{groupId}. */
    void publish(User coordinator, Defense defense, GradeCalculator.Breakdown breakdown,
                 Map<String, String> milestoneLines, Callback<Void> callback);

    void unpublish(String groupId, Callback<Void> callback);

    /** Coordinator: staff who can sit on a panel (supervisors, committee, faculty): uid → "Name · role". */
    Subscription observeStaff(Callback<Map<String, String>> callback);
}
