package com.threadguard.model;

/**
 * Configuration parameters for a concurrency test run.
 */
public class ScenarioConfig {
    private ScenarioType scenarioType = ScenarioType.BOUNDED_BUFFER_CONTENTION;
    private int numThreads = 30;
    private int poolCapacity = 6;
    private int iterationsPerThread = 15;
    private long holdDurationMs = 20;
    private long maxWaitMs = 1500;
    private boolean fairLock = false;
    private boolean blockWhenExhausted = true;

    public ScenarioConfig() {}

    public ScenarioConfig(ScenarioType scenarioType, int numThreads, int poolCapacity,
                          int iterationsPerThread, long holdDurationMs, long maxWaitMs,
                          boolean fairLock, boolean blockWhenExhausted) {
        this.scenarioType = scenarioType;
        this.numThreads = numThreads;
        this.poolCapacity = poolCapacity;
        this.iterationsPerThread = iterationsPerThread;
        this.holdDurationMs = holdDurationMs;
        this.maxWaitMs = maxWaitMs;
        this.fairLock = fairLock;
        this.blockWhenExhausted = blockWhenExhausted;
    }

    public ScenarioType getScenarioType() {
        return scenarioType;
    }

    public void setScenarioType(ScenarioType scenarioType) {
        this.scenarioType = scenarioType;
    }

    public int getNumThreads() {
        return numThreads;
    }

    public void setNumThreads(int numThreads) {
        this.numThreads = numThreads;
    }

    public int getPoolCapacity() {
        return poolCapacity;
    }

    public void setPoolCapacity(int poolCapacity) {
        this.poolCapacity = poolCapacity;
    }

    public int getIterationsPerThread() {
        return iterationsPerThread;
    }

    public void setIterationsPerThread(int iterationsPerThread) {
        this.iterationsPerThread = iterationsPerThread;
    }

    public long getHoldDurationMs() {
        return holdDurationMs;
    }

    public void setHoldDurationMs(long holdDurationMs) {
        this.holdDurationMs = holdDurationMs;
    }

    public long getMaxWaitMs() {
        return maxWaitMs;
    }

    public void setMaxWaitMs(long maxWaitMs) {
        this.maxWaitMs = maxWaitMs;
    }

    public boolean isFairLock() {
        return fairLock;
    }

    public void setFairLock(boolean fairLock) {
        this.fairLock = fairLock;
    }

    public boolean isBlockWhenExhausted() {
        return blockWhenExhausted;
    }

    public void setBlockWhenExhausted(boolean blockWhenExhausted) {
        this.blockWhenExhausted = blockWhenExhausted;
    }
}
