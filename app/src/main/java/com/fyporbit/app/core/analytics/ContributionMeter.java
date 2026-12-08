package com.fyporbit.app.core.analytics;

import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fair-share meter: how much of the group's APPROVED work each member delivered. It answers the most
 * common FYP complaint ("one member does nothing") with evidence instead of arguments. Only approved
 * tasks count, so marking your own task done does not inflate your share.
 */
public final class ContributionMeter {

    /** One member's share. */
    public static final class Share {
        public final String uid;
        public final String name;
        public final int approved;
        public final int assigned;
        public final int percent;
        public final boolean low;

        Share(String uid, String name, int approved, int assigned, int percent, boolean low) {
            this.uid = uid;
            this.name = name;
            this.approved = approved;
            this.assigned = assigned;
            this.percent = percent;
            this.low = low;
        }
    }

    /** Shares of all members plus a one-line verdict. */
    public static final class Report {
        public final List<Share> shares;
        public final int fairPercent;
        public final int approvedTotal;

        Report(List<Share> shares, int fairPercent, int approvedTotal) {
            this.shares = Collections.unmodifiableList(shares);
            this.fairPercent = fairPercent;
            this.approvedTotal = approvedTotal;
        }

        public String verdict() {
            if (approvedTotal == 0) return "No approved work yet: shares appear after the first approval";
            List<String> low = new ArrayList<>();
            for (Share s : shares) if (s.low) low.add(s.name);
            return low.isEmpty() ? "Work is shared fairly" : "Below half of a fair share: " + String.join(", ", low);
        }
    }

    private ContributionMeter() {
    }

    /**
     * @param members uid → name of every group member (members with no tasks still appear, at 0%)
     */
    public static Report evaluate(Map<String, String> members, List<Task> tasks) {
        Map<String, int[]> counts = new LinkedHashMap<>();             // uid → {approved, assigned}
        for (String uid : members.keySet()) counts.put(uid, new int[2]);
        int total = 0;
        for (Task t : tasks) {
            int[] c = counts.get(t.getAssigneeUid());
            if (c == null) continue;                                   // assigned to someone who left
            c[1]++;
            if (t.getStatus() == TaskStatus.APPROVED) {
                c[0]++;
                total++;
            }
        }
        int n = Math.max(1, members.size());
        int fair = Math.round(100f / n);
        List<Share> shares = new ArrayList<>();
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            int approved = e.getValue()[0];
            int percent = total == 0 ? 0 : Math.round(approved * 100f / total);
            boolean low = total > 0 && members.size() > 1 && percent < fair / 2f;
            shares.add(new Share(e.getKey(), members.get(e.getKey()), approved, e.getValue()[1], percent, low));
        }
        shares.sort((a, b) -> Integer.compare(b.percent, a.percent));
        return new Report(shares, fair, total);
    }
}
