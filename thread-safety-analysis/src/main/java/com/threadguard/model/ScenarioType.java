package com.threadguard.model;

/**
 * Supported Operating Systems Concurrency Scenarios.
 */
public enum ScenarioType {
    BOUNDED_BUFFER_CONTENTION(
            "High-Contention Bounded Buffer",
            "Simulates intense producer-consumer traffic contending for a small resource pool. Tests condition queues (notEmpty / notFull) and mutual exclusion."
    ),
    FAIR_VS_NONFAIR_LOCK(
            "Fair vs Non-Fair Lock Comparison",
            "Compares throughput vs starvation. Demonstrates how ReentrantLock fairness affects thread wait-time variance and thread scheduling order."
    ),
    SPURIOUS_WAKEUP_TIMEOUT(
            "Timeout & Spurious Wakeup Stress",
            "Forces pool exhaustion and tests timed condition waits. Verifies condition while-loop safeguards (as fixed in POOL-418/POOL-420)."
    ),
    RACE_CONDITION_INVALIDATION(
            "Concurrent Invalidation Race Stress",
            "Stress-tests simultaneous borrow, return, and invalidate invocations on shared resources (POOL-419 safeguards against state corruption)."
    ),
    DEADLOCK_STRESS(
            "Deadlock Freedom & Circular Wait Probe",
            "Stresses multi-resource nested borrows across competing threads while continuously running ThreadMXBean cycle detection."
    );

    private final String title;
    private final String description;

    ScenarioType(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }
}
