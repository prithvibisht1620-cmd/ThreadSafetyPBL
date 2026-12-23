package com.threadguard.model;

/**
 * State snapshot of a single worker thread for UI matrix visualization.
 */
public class ThreadSnapshot {
    private final int threadIndex;
    private final String threadName;
    private final String state; // IDLE, BORROWING, HOLDING, WAITING, RETURNING, TIMEOUT, ERROR, COMPLETED
    private final int currentResourceId;
    private final long operationsCompleted;
    private final long lastLatencyMs;

    public ThreadSnapshot(int threadIndex, String threadName, String state,
                          int currentResourceId, long operationsCompleted, long lastLatencyMs) {
        this.threadIndex = threadIndex;
        this.threadName = threadName;
        this.state = state;
        this.currentResourceId = currentResourceId;
        this.operationsCompleted = operationsCompleted;
        this.lastLatencyMs = lastLatencyMs;
    }

    public int getThreadIndex() {
        return threadIndex;
    }

    public String getThreadName() {
        return threadName;
    }

    public String getState() {
        return state;
    }

    public int getCurrentResourceId() {
        return currentResourceId;
    }

    public long getOperationsCompleted() {
        return operationsCompleted;
    }

    public long getLastLatencyMs() {
        return lastLatencyMs;
    }
}
