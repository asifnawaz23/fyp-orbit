package com.fyporbit.app.core.assistant;

import androidx.annotation.Nullable;

import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.data.model.Role;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The "Smart tools" row on the dashboard: one tap to each problem-solving feature for this role.
 * Pure Java (no Android views) so it is unit tested. A tool with no module opens the assistant.
 */
public final class SmartTools {

    public static final class Tool {
        public final String label;
        @Nullable public final Module module;

        Tool(String label, @Nullable Module module) {
            this.label = label;
            this.module = module;
        }

        public boolean opensAssistant() {
            return module == null;
        }
    }

    private SmartTools() {
    }

    public static List<Tool> forRole(@Nullable Role role) {
        List<Tool> t = new ArrayList<>();
        if (role == null || role == Role.PENDING) return Collections.emptyList();
        t.add(new Tool("🤖 Ask Orbit", null));
        switch (role) {
            case STUDENT:
                t.add(new Tool("🎤 Viva Coach", Module.VIVA));
                t.add(new Tool("🆘 I'm stuck", Module.HELP_DESK));
                t.add(new Tool("🗓️ Am I on track?", Module.PLANNER));
                t.add(new Tool("🛡️ Am I ready?", Module.RESULTS));
                t.add(new Tool("⚖️ Fair share", Module.WORKSPACE));
                break;
            case SUPERVISOR:
                t.add(new Tool("🚨 Risky groups", Module.TASKS));
                t.add(new Tool("🎓 My panels", Module.PANELS));
                t.add(new Tool("📊 Workload", Module.WORKLOAD));
                break;
            case COMMITTEE:
                t.add(new Tool("🔍 Copy check", Module.SIMILARITY));
                t.add(new Tool("🤝 Best match", Module.MATCHING));
                t.add(new Tool("🎓 My panels", Module.PANELS));
                break;
            case FACULTY:
                t.add(new Tool("🎓 My panels", Module.PANELS));
                t.add(new Tool("📊 Workload", Module.WORKLOAD));
                break;
            case COORDINATOR:
                t.add(new Tool("🗓️ Clash-free defense", Module.DEFENSE));
                t.add(new Tool("📤 Publish grades", Module.GRADES));
                t.add(new Tool("📊 Workload", Module.WORKLOAD));
                break;
            default:
                break;
        }
        return Collections.unmodifiableList(t);
    }
}
