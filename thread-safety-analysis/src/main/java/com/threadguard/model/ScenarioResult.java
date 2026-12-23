package com.threadguard.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Result summary produced when a scenario run completes.
 */
public class ScenarioResult {
    private final String id;
    private final String scenarioName;
    private final long timestamp;
    private final ScenarioConfig config;
    private final long totalExecutionTimeMs;
    private final long totalOperations;
    private final double averageThroughputOpsPerSec;

    // Latency
    private final double p50LatencyMs;
    private final double p95LatencyMs;
    private final double p99LatencyMs;
    private final double maxLatencyMs;

    // Invariants
    private final boolean allInvariantsPassed;
    private final boolean mutualExclusionPassed;
    private final boolean boundedCapacityPassed;
    private final boolean deadlockFreePassed;
    private final boolean resourceConservationPassed;
    private final List<String> violations;

    public ScenarioResult(String id, String scenarioName, long timestamp, ScenarioConfig config,
                          long totalExecutionTimeMs, long totalOperations, double averageThroughputOpsPerSec,
                          double p50LatencyMs, double p95LatencyMs, double p99LatencyMs, double maxLatencyMs,
                          boolean mutualExclusionPassed, boolean boundedCapacityPassed,
                          boolean deadlockFreePassed, boolean resourceConservationPassed,
                          List<String> violations) {
        this.id = id;
        this.scenarioName = scenarioName;
        this.timestamp = timestamp;
        this.config = config;
        this.totalExecutionTimeMs = totalExecutionTimeMs;
        this.totalOperations = totalOperations;
        this.averageThroughputOpsPerSec = averageThroughputOpsPerSec;
        this.p50LatencyMs = p50LatencyMs;
        this.p95LatencyMs = p95LatencyMs;
        this.p99LatencyMs = p99LatencyMs;
        this.maxLatencyMs = maxLatencyMs;
        this.mutualExclusionPassed = mutualExclusionPassed;
        this.boundedCapacityPassed = boundedCapacityPassed;
        this.deadlockFreePassed = deadlockFreePassed;
        this.resourceConservationPassed = resourceConservationPassed;
        this.violations = violations != null ? violations : new ArrayList<>();
        this.allInvariantsPassed = mutualExclusionPassed && boundedCapacityPassed && deadlockFreePassed && resourceConservationPassed && this.violations.isEmpty();
    }

    public String getId() {
        return id;
    }

    public String getScenarioName() {
        return scenarioName;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public ScenarioConfig getConfig() {
        return config;
    }

    public long getTotalExecutionTimeMs() {
        return totalExecutionTimeMs;
    }

    public long getTotalOperations() {
        return totalOperations;
    }

    public double getAverageThroughputOpsPerSec() {
        return averageThroughputOpsPerSec;
    }

    public double getP50LatencyMs() {
        return p50LatencyMs;
    }

    public double getP95LatencyMs() {
        return p95LatencyMs;
    }

    public double getP99LatencyMs() {
        return p99LatencyMs;
    }

    public double getMaxLatencyMs() {
        return maxLatencyMs;
    }

    public boolean isAllInvariantsPassed() {
        return allInvariantsPassed;
    }

    public boolean isMutualExclusionPassed() {
        return mutualExclusionPassed;
    }

    public boolean isBoundedCapacityPassed() {
        return boundedCapacityPassed;
    }

    public boolean isDeadlockFreePassed() {
        return deadlockFreePassed;
    }

    public boolean isResourceConservationPassed() {
        return resourceConservationPassed;
    }

    public List<String> getViolations() {
        return violations;
    }
}
