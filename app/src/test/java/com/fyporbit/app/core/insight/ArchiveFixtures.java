package com.fyporbit.app.core.insight;

import com.fyporbit.app.data.model.ArchiveProject;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Loads the same fictional archive the emulator seed uses (tools/seed/archive-fixtures.json). */
final class ArchiveFixtures {

    private ArchiveFixtures() {
    }

    static List<ArchiveProject> load() throws Exception {
        File f = new File("../tools/seed/archive-fixtures.json");            // unit tests run in app/
        if (!f.exists()) f = new File("tools/seed/archive-fixtures.json");
        JSONArray arr = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8))
                .getJSONArray("projects");
        List<ArchiveProject> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            List<String> tech = new ArrayList<>();
            JSONArray t = o.getJSONArray("technologies");
            for (int j = 0; j < t.length(); j++) tech.add(t.getString(j));
            out.add(new ArchiveProject(o.getString("id"), o.getString("title"), o.getInt("year"),
                    o.getString("domain"), "", o.getString("description"), TechCatalog.toolsOf(tech),
                    TechCatalog.languagesOf(tech), "", o.getString("supervisorName"), o.getString("groupName"), null));
        }
        return out;
    }
}
