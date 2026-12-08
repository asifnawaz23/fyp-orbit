package com.fyporbit.app.core.analytics;

import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.SupervisorLoad;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Staff workload: supervised groups (out of the cap) plus upcoming defense panels. Lets the coordinator
 * spread panel duty fairly instead of always asking the same teachers.
 * Points = 2 per supervised group + 1 per upcoming panel. Heavy ≥ 8, Balanced ≥ 3, otherwise Light.
 */
public final class Workload {

    /** One staff member's load. */
    public static final class Entry {
        public final String uid;
        public final String name;
        public final int groups;
        public final int cap;
        public final int panels;
        public final int points;

        Entry(String uid, String name, int groups, int cap, int panels) {
            this.uid = uid;
            this.name = name;
            this.groups = groups;
            this.cap = cap;
            this.panels = panels;
            this.points = 2 * groups + panels;
        }

        public String level() {
            return points >= 8 ? "Heavy" : points >= 3 ? "Balanced" : "Light";
        }

        public String describe() {
            return (cap > 0 ? groups + "/" + cap + " groups" : "no supervision") + " · " + panels + " panel"
                    + (panels == 1 ? "" : "s");
        }
    }

    private Workload() {
    }

    /**
     * @param staff uid → name of every staff member to list
     * @param loads supervisors' capacity records (others have none)
     */
    public static List<Entry> compute(Map<String, String> staff, List<SupervisorLoad> loads, List<Defense> defenses,
                                      long now) {
        Map<String, SupervisorLoad> byUid = new HashMap<>();
        for (SupervisorLoad l : loads) byUid.put(l.getSupervisorUid(), l);
        List<Entry> out = new ArrayList<>();
        for (Map.Entry<String, String> s : staff.entrySet()) {
            SupervisorLoad l = byUid.get(s.getKey());
            int panels = 0;
            for (Defense d : defenses) if (d.endsAtMillis() > now && d.isOnPanel(s.getKey())) panels++;
            out.add(new Entry(s.getKey(), s.getValue(), l == null ? 0 : l.getAssignedCount(), l == null ? 0 : l.getCap(), panels));
        }
        out.sort((a, b) -> {
            int c = Integer.compare(b.points, a.points);
            return c != 0 ? c : a.name.compareTo(b.name);
        });
        return Collections.unmodifiableList(out);
    }
}
