package com.fyporbit.app.data.model;

/**
 * App modules a dashboard tile can open. The model only names the module; the UI layer
 * (ModuleRouter) decides which screen that is, so data classes never depend on Activities.
 */
public enum Module {
    GROUP_AND_PROPOSAL,
    REVIEW_QUEUE,
    ALLOCATION,
    ASSIGNED_GROUPS,
    FACULTY_PROFILE,
    WORKSPACE,
    PIPELINE,
    STAFF_REQUESTS,
    SUPERVISOR_MEETINGS,
    TASKS,
    LATE_WORK,
    MEETINGS,
    CHAT,
    RESULTS,
    SIMILARITY,
    CHARTS,
    ARCHIVE,
    TRENDS,
    DEFENSE,
    GRADES,
    WORKLOAD,
    ANNOUNCEMENTS,
    IDEAS,
    MATCHING,
    PANELS,
    VIVA,
    HELP_DESK,
    PLANNER,
    GROUP_FINDER
}
