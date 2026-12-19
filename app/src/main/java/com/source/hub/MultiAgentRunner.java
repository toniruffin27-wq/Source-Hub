package com.source.hub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Parallel Multi-Agent Fleet Runner with shared state bus and real Agent-to-Agent Handoffs.
 */
public final class MultiAgentRunner {

    public interface AgentTask {
        String run(String agentName, String inputPayload, Map<String, String> sharedState) throws Exception;
    }

    public static final class AgentStatus {
        public final String agentName;
        public volatile String state;
        public volatile String output;

        public AgentStatus(String agentName, String state, String output) {
            this.agentName = agentName;
            this.state = state;
            this.output = output;
        }
    }

    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Map<String, String> sharedState = new ConcurrentHashMap<>();
    private final Map<String, AgentStatus> statuses = new ConcurrentHashMap<>();

    public Map<String, String> runParallel(Map<String, Callable<String>> agents) {
        Map<String, Future<String>> futures = new ConcurrentHashMap<>();
        for (Map.Entry<String, Callable<String>> e : agents.entrySet()) {
            String name = e.getKey();
            statuses.put(name, new AgentStatus(name, "RUNNING", ""));
            futures.put(name, pool.submit(() -> {
                try {
                    String out = e.getValue().call();
                    sharedState.put(name + ".output", out == null ? "" : out);
                    statuses.put(name, new AgentStatus(name, "DONE", out == null ? "" : out));
                    return out == null ? "" : out;
                } catch (Exception ex) {
                    statuses.put(name, new AgentStatus(name, "ERROR", String.valueOf(ex.getMessage())));
                    return "ERROR: " + ex.getMessage();
                }
            }));
        }
        Map<String, String> results = new ConcurrentHashMap<>();
        for (Map.Entry<String, Future<String>> e : futures.entrySet()) {
            try {
                results.put(e.getKey(), e.getValue().get());
            } catch (Exception ex) {
                results.put(e.getKey(), "ERROR: " + ex.getMessage());
            }
        }
        return results;
    }

    /**
     * Real Agent-to-Agent Handoff chain: Agent B receives Agent A's structured output, Agent C receives B's, etc.
     */
    public List<AgentStatus> runHandoffPipeline(List<String> agentNames, String initialInput, AgentTask executor) {
        List<AgentStatus> trace = new ArrayList<>();
        String carry = initialInput == null ? "" : initialInput;
        for (String name : agentNames) {
            AgentStatus st = new AgentStatus(name, "RUNNING", "");
            statuses.put(name, st);
            try {
                String out = executor.run(name, carry, sharedState);
                carry = out == null ? "" : out;
                sharedState.put(name + ".handoff", carry);
                st.state = "HANDED_OFF";
                st.output = carry;
            } catch (Exception ex) {
                st.state = "ERROR";
                st.output = String.valueOf(ex.getMessage());
                trace.add(st);
                break;
            }
            trace.add(st);
        }
        return trace;
    }

    public Map<String, String> getSharedState() {
        return Collections.unmodifiableMap(sharedState);
    }

    public Map<String, AgentStatus> getStatuses() {
        return Collections.unmodifiableMap(statuses);
    }

    public void shutdown() {
        pool.shutdownNow();
    }
}
