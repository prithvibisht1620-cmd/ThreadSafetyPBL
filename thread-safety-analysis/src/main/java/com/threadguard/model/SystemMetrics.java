package com.threadguard.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Snapshot of real-time metrics streamed to the UI dashboard.
 */
public class SystemMetrics {
    private String scenarioName;
    private String status; // IDLE, RUNNING, COMPLETED, STOPPED, FAILED
    private long elapsedMillis;
    private double progressPercent;

    // Resource Pool Metrics
    private int activeObjects;
    private int idleObjects;
    private int maxTotal;
    private int waitQueueLength;

    // Counters
    private long totalCreated;
    private long totalDestroyed;
    private long totalBorrows;
    private long totalReturns;
    private long totalTimeouts;
    private long totalFailures;
    private double currentThroughputOpsPerSec;

    // Invariants
    private boolean mutualExclusionPassed = true;
    private boolean boundedCapacityPassed = true;
    private boolean deadlockFreePassed = true;
    private boolean resourceConservationPassed = true;
    private int totalViolations = 0;
    private List<String> recentViolations = new ArrayList<>();

    // Real-time Thread Snapshots
    private List<ThreadSnapshot> threadSnapshots = new ArrayList<>();

    // Recent Log Messages
    private List<String> logs = new ArrayList<>();

    public SystemMetrics() {}

    // Getters and Setters
    public String getScenarioName() {
        return scenarioName;
    }

    public void setScenarioName(String scenarioName) {
        this.scenarioName = scenarioName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public void setElapsedMillis(long elapsedMillis) {
        this.elapsedMillis = elapsedMillis;
    }

    public double getProgressPercent() {
        return progressPercent;
    }

    public void setProgressPercent(double progressPercent) {
        this.progressPercent = progressPercent;
    }

    public int getActiveObjects() {
        return activeObjects;
    }

    public void setActiveObjects(int activeObjects) {
        this.activeObjects = activeObjects;
    }

    public int getIdleObjects() {
        return idleObjects;
    }

    public void setIdleObjects(int idleObjects) {
        this.idleObjects = idleObjects;
    }

    public int getMaxTotal() {
        return maxTotal;
    }

    public void setMaxTotal(int maxTotal) {
        this.maxTotal = maxTotal;
    }

    public int getWaitQueueLength() {
        return waitQueueLength;
    }

    public void setWaitQueueLength(int waitQueueLength) {
        this.waitQueueLength = waitQueueLength;
    }

    public long getTotalCreated() {
        return totalCreated;
    }

    public void setTotalCreated(long totalCreated) {
        this.totalCreated = totalCreated;
    }

    public long getTotalDestroyed() {
        return totalDestroyed;
    }

    public void setTotalDestroyed(long totalDestroyed) {
        this.totalDestroyed = totalDestroyed;
    }

    public long getTotalBorrows() {
        return totalBorrows;
    }

    public void setTotalBorrows(long totalBorrows) {
        this.totalBorrows = totalBorrows;
    }

    public long getTotalReturns() {
        return totalReturns;
    }

    public void setTotalReturns(long totalReturns) {
        this.totalReturns = totalReturns;
    }

    public long getTotalTimeouts() {
        return totalTimeouts;
    }

    public void setTotalTimeouts(long totalTimeouts) {
        this.totalTimeouts = totalTimeouts;
    }

    public long getTotalFailures() {
        return totalFailures;
    }

    public void setTotalFailures(long totalFailures) {
        this.totalFailures = totalFailures;
    }

    public double getCurrentThroughputOpsPerSec() {
        return currentThroughputOpsPerSec;
    }

    public void setCurrentThroughputOpsPerSec(double currentThroughputOpsPerSec) {
        this.currentThroughputOpsPerSec = currentThroughputOpsPerSec;
    }

    public boolean isMutualExclusionPassed() {
        return mutualExclusionPassed;
    }

    public void setMutualExclusionPassed(boolean mutualExclusionPassed) {
        this.mutualExclusionPassed = mutualExclusionPassed;
    }

    public boolean isBoundedCapacityPassed() {
        return boundedCapacityPassed;
    }

    public void setBoundedCapacityPassed(boolean boundedCapacityPassed) {
        this.boundedCapacityPassed = boundedCapacityPassed;
    }

    public boolean isDeadlockFreePassed() {
        return deadlockFreePassed;
    }

    public void setDeadlockFreePassed(boolean deadlockFreePassed) {
        this.deadlockFreePassed = deadlockFreePassed;
    }

    public boolean isResourceConservationPassed() {
        return resourceConservationPassed;
    }

    public void setResourceConservationPassed(boolean resourceConservationPassed) {
        this.resourceConservationPassed = resourceConservationPassed;
    }

    public int getTotalViolations() {
        return totalViolations;
    }

    public void setTotalViolations(int totalViolations) {
        this.totalViolations = totalViolations;
    }

    public List<String> getRecentViolations() {
        return recentViolations;
    }

    public void setRecentViolations(List<String> recentViolations) {
        this.recentViolations = recentViolations;
    }

    public List<ThreadSnapshot> getThreadSnapshots() {
        return threadSnapshots;
    }

    public void setThreadSnapshots(List<ThreadSnapshot> threadSnapshots) {
        this.threadSnapshots = threadSnapshots;
    }

    public List<String> getLogs() {
        return logs;
    }

    public void setLogs(List<String> logs) {
        this.logs = logs;
    }
}
