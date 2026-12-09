package com.fyporbit.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.core.assistant.SmartTools;
import com.fyporbit.app.data.model.Module;
import com.fyporbit.app.data.model.Role;

import org.junit.Test;

import java.util.List;

public class SmartToolsTest {

    @Test
    public void everyStaffAndStudentRoleStartsWithTheAssistant() {
        for (Role r : new Role[]{Role.STUDENT, Role.SUPERVISOR, Role.COMMITTEE, Role.FACULTY, Role.COORDINATOR}) {
            List<SmartTools.Tool> t = SmartTools.forRole(r);
            assertTrue(r + " has tools", t.size() >= 3);
            assertTrue(t.get(0).opensAssistant());
        }
    }

    @Test
    public void pendingStaffGetsNoTools() {
        assertTrue(SmartTools.forRole(Role.PENDING).isEmpty());
        assertTrue(SmartTools.forRole(null).isEmpty());
    }

    @Test
    public void supervisorRiskyGroupsOpensTaskReviews() {
        assertEquals(Module.TASKS, SmartTools.forRole(Role.SUPERVISOR).get(1).module);
        assertEquals(Module.DEFENSE, SmartTools.forRole(Role.COORDINATOR).get(1).module);
    }
}
