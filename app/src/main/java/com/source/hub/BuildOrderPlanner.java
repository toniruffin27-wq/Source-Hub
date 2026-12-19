package com.source.hub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Autonomous Build-Order Prioritization:
 * Topologically orders and prioritizes multi-app builds, fixes, and dependent tasks
 * based on dependencies, blockers, and urgency (with cycle detection).
 */
public final class BuildOrderPlanner {

    public static final class BuildTask {
        public final String id;
        public final String label;
        public final int urgency; // higher = more urgent (1..100)
        public final boolean blocked;
        public final List<String> dependsOn;

        public BuildTask(String id, String label, int urgency, boolean blocked, List<String> dependsOn) {
            this.id = id;
            this.label = label;
            this.urgency = urgency;
            this.blocked = blocked;
            this.dependsOn = dependsOn == null ? Collections.emptyList() : new ArrayList<>(dependsOn);
        }
    }

    public static final class PlanResult {
        public final List<BuildTask> ordered;
        public final List<BuildTask> deferredBlocked;
        public final boolean hasCycle;

        public PlanResult(List<BuildTask> ordered, List<BuildTask> deferredBlocked, boolean hasCycle) {
            this.ordered = ordered;
            this.deferredBlocked = deferredBlocked;
            this.hasCycle = hasCycle;
        }
    }

    public PlanResult plan(List<BuildTask> tasks) {
        List<BuildTask> deferred = new ArrayList<>();
        Map<String, BuildTask> active = new HashMap<>();
        for (BuildTask t : tasks) {
            if (t.blocked) deferred.add(t);
            else active.put(t.id, t);
        }

        Map<String, Integer> indeg = new HashMap<>();
        Map<String, List<String>> adj = new HashMap<>();
        for (String id : active.keySet()) {
            indeg.put(id, 0);
            adj.put(id, new ArrayList<>());
        }

        for (BuildTask t : active.values()) {
            for (String dep : t.dependsOn) {
                if (active.containsKey(dep)) {
                    adj.get(dep).add(t.id);
                    indeg.put(t.id, indeg.get(t.id) + 1);
                }
            }
        }

        PriorityQueue<BuildTask> pq = new PriorityQueue<>((a, b) -> {
            int cmp = Integer.compare(b.urgency, a.urgency);
            return cmp != 0 ? cmp : a.id.compareTo(b.id);
        });
        for (Map.Entry<String, Integer> e : indeg.entrySet()) {
            if (e.getValue() == 0) pq.add(active.get(e.getKey()));
        }

        List<BuildTask> ordered = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        while (!pq.isEmpty()) {
            BuildTask cur = pq.poll();
            ordered.add(cur);
            visited.add(cur.id);
            for (String next : adj.get(cur.id)) {
                int nd = indeg.get(next) - 1;
                indeg.put(next, nd);
                if (nd == 0) pq.add(active.get(next));
            }
        }

        boolean hasCycle = visited.size() < active.size();
        return new PlanResult(ordered, deferred, hasCycle);
    }
}
