package com.fyporbit.app.ui.dashboard;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.ui.announcements.AnnouncementsActivity;
import com.fyporbit.app.ui.chat.ChatActivity;
import com.fyporbit.app.ui.committee.AllocationActivity;
import com.fyporbit.app.ui.meetings.MeetingsActivity;
import com.fyporbit.app.ui.committee.PipelineActivity;
import com.fyporbit.app.ui.coordinator.StaffRequestsActivity;
import com.fyporbit.app.ui.committee.ReviewQueueActivity;
import com.fyporbit.app.ui.faculty.ExpertiseActivity;
import com.fyporbit.app.ui.grading.DefenseScheduleActivity;
import com.fyporbit.app.ui.grading.GradesActivity;
import com.fyporbit.app.ui.grading.PanelsActivity;
import com.fyporbit.app.ui.grading.ResultsActivity;
import com.fyporbit.app.ui.grading.WorkloadActivity;
import com.fyporbit.app.ui.group.GroupActivity;
import com.fyporbit.app.ui.insight.ArchiveActivity;
import com.fyporbit.app.ui.insight.IdeasActivity;
import com.fyporbit.app.ui.insight.MatchingActivity;
import com.fyporbit.app.ui.insight.SimilarityQueueActivity;
import com.fyporbit.app.ui.insight.TrendsActivity;
import com.fyporbit.app.ui.supervisor.SupervisedGroupsActivity;
import com.fyporbit.app.ui.workspace.WorkspaceActivity;

/** Maps a dashboard module to its screen. Returns null for modules of later phases. */
public final class ModuleRouter {

    private ModuleRouter() {
    }

    @Nullable
    public static Intent intentFor(Context c, Module module) {
        switch (module) {
            case GROUP_AND_PROPOSAL:
                return new Intent(c, GroupActivity.class);
            case REVIEW_QUEUE:
                return new Intent(c, ReviewQueueActivity.class);
            case ALLOCATION:
                return new Intent(c, AllocationActivity.class);
            case ASSIGNED_GROUPS:
                return new Intent(c, SupervisedGroupsActivity.class);
            case FACULTY_PROFILE:
                return new Intent(c, ExpertiseActivity.class);
            case WORKSPACE:
                return WorkspaceActivity.forMyGroup(c);
            case TASKS:
                return com.fyporbit.app.ui.supervisor.ReviewInboxActivity.intent(c,
                        com.fyporbit.app.core.analytics.ReviewInbox.Mode.TO_REVIEW);
            case LATE_WORK:
                return com.fyporbit.app.ui.supervisor.ReviewInboxActivity.intent(c,
                        com.fyporbit.app.core.analytics.ReviewInbox.Mode.LATE);
            case CHARTS:
                return new Intent(c, SupervisedGroupsActivity.class);
            case PIPELINE:
                return new Intent(c, PipelineActivity.class);
            case STAFF_REQUESTS:
                return new Intent(c, StaffRequestsActivity.class);
            case MEETINGS:
                return MeetingsActivity.intent(c, null);      // student: own group
            case CHAT:
                return ChatActivity.intent(c, null);          // student: own group
            case SUPERVISOR_MEETINGS:
                return new Intent(c, SupervisedGroupsActivity.class);
            case ANNOUNCEMENTS:
                return new Intent(c, AnnouncementsActivity.class);
            case ARCHIVE:
                return new Intent(c, ArchiveActivity.class);
            case TRENDS:
                return new Intent(c, TrendsActivity.class);
            case SIMILARITY:
                return new Intent(c, SimilarityQueueActivity.class);
            case IDEAS:
                return new Intent(c, IdeasActivity.class);
            case MATCHING:
                return new Intent(c, MatchingActivity.class);
            case DEFENSE:
                return new Intent(c, DefenseScheduleActivity.class);
            case GRADES:
                return new Intent(c, GradesActivity.class);
            case GROUP_FINDER:
                return new Intent(c, com.fyporbit.app.ui.group.GroupFinderActivity.class);
            case VIVA:
                return new Intent(c, com.fyporbit.app.ui.viva.VivaActivity.class);
            case HELP_DESK:
                return com.fyporbit.app.ui.help.HelpDeskActivity.intent(c, null);
            case PLANNER:
                return com.fyporbit.app.ui.plan.PlannerActivity.intent(c, null);
            case RESULTS:
                return new Intent(c, ResultsActivity.class);
            case WORKLOAD:
                return new Intent(c, WorkloadActivity.class);
            case PANELS:
                return new Intent(c, PanelsActivity.class);
            default:
                return null;
        }
    }
}
