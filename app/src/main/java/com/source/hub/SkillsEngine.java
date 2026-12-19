package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Skills Library + "Teach a task" Browser Action Recorder & Replayable Script Builder.
 */
public final class SkillsEngine {

    public static final class Skill {
        public final String id;
        public final String name;
        public final List<String> steps;

        public Skill(String id, String name, List<String> steps) {
            this.id = id;
            this.name = name;
            this.steps = new ArrayList<>(steps);
        }
    }

    private final File file;
    private final List<String> activeRecording = new ArrayList<>();
    private boolean recording = false;

    public SkillsEngine(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "skills-library.json");
    }

    public synchronized void startRecording() {
        activeRecording.clear();
        recording = true;
    }

    public synchronized void recordAction(String action) {
        if (recording && action != null && !action.trim().isEmpty()) {
            activeRecording.add(action.trim());
        }
    }

    public synchronized boolean isRecording() {
        return recording;
    }

    public synchronized Skill stopAndSaveRecording(String skillName) {
        recording = false;
        Skill s = saveSkill(skillName, new ArrayList<>(activeRecording));
        activeRecording.clear();
        return s;
    }

    public synchronized Skill saveSkill(String name, List<String> steps) {
        List<Skill> all = list();
        Skill s = new Skill("skill-" + System.currentTimeMillis(),
                (name == null || name.trim().isEmpty()) ? "Recorded Skill" : name.trim(),
                steps == null ? new ArrayList<>() : steps);
        all.add(0, s);
        persist(all);
        return s;
    }

    public synchronized boolean deleteSkill(String id) {
        List<Skill> all = list();
        boolean removed = all.removeIf(s -> s.id.equals(id));
        if (removed) persist(all);
        return removed;
    }

    public synchronized List<Skill> list() {
        List<Skill> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), 200_000)];
            int n = in.read(buf);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(buf, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                List<String> steps = new ArrayList<>();
                JSONArray st = o.optJSONArray("steps");
                if (st != null) for (int j = 0; j < st.length(); j++) steps.add(st.optString(j));
                out.add(new Skill(o.optString("id"), o.optString("name"), steps));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public String buildReplayJavascript(Skill s) {
        StringBuilder js = new StringBuilder("(function(){");
        for (String step : s.steps) {
            if (step.startsWith("CLICK:")) {
                String sel = step.substring(6).trim();
                js.append("var e=document.querySelector(").append(JSONObject.quote(sel)).append(");if(e)e.click();");
            } else if (step.startsWith("FILL:")) {
                int eq = step.indexOf('=');
                if (eq > 5) {
                    String sel = step.substring(5, eq).trim();
                    String val = step.substring(eq + 1);
                    js.append("var e=document.querySelector(").append(JSONObject.quote(sel))
                            .append(");if(e){e.value=").append(JSONObject.quote(val)).append(";e.dispatchEvent(new Event('input',{bubbles:true}));}");
                }
            }
        }
        js.append("return 'replayed';})();");
        return js.toString();
    }

    private void persist(List<Skill> all) {
        try {
            JSONArray arr = new JSONArray();
            for (Skill s : all) {
                JSONArray st = new JSONArray();
                for (String step : s.steps) st.put(step);
                arr.put(new JSONObject().put("id", s.id).put("name", s.name).put("steps", st));
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
