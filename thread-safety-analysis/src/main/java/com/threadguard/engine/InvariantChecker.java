package com.threadguard.engine;

import com.threadguard.model.ResourceItem;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Real-time Invariant Verification Engine for OS Concurrency Guarantees.
 */
public class InvariantChecker {

    private final AtomicBoolean mutualExclusionPassed = new AtomicBoolean(true);
    private final AtomicBoolean boundedCapacityPassed = new AtomicBoolean(true);
    private final AtomicBoolean deadlockFreePassed = new AtomicBoolean(true);
    private final AtomicBoolean resourceConservationPassed = new AtomicBoolean(true);

    private final AtomicInteger violationCounter = new AtomicInteger(0);
    private final List<String> violations = Collections.synchronizedList(new ArrayList<>());

    // Active leases map: resourceId -> threadId
    private final ConcurrentHashMap<Integer, Long> activeLeases = new ConcurrentHashMap<>();
    private final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

    /**
     * Invariant 1: Mutual Exclusion
     * Assert that no two threads can hold the same resource concurrently.
     */
    public boolean verifyAcquire(ResourceItem resource, Thread thread, int maxTotal) {
        Long previousThreadId = activeLeases.putIfAbsent(resource.getId(), thread.getId());
        if (previousThreadId != null && previousThreadId != thread.getId()) {
            recordViolation(String.format("MUTUAL EXCLUSION VIOLATION: Resource #%d acquired by Thread [%s] while already leased to Thread [id=%d]",
                    resource.getId(), thread.getName(), previousThreadId));
            mutualExclusionPassed.set(false);
            return false;
        }

        boolean itemLevelAcquired = resource.acquire(thread);
        if (!itemLevelAcquired) {
            recordViolation(String.format("MUTUAL EXCLUSION VIOLATION: Item level check failed for Resource #%d by Thread [%s]",
                    resource.getId(), thread.getName()));
            mutualExclusionPassed.set(false);
            return false;
        }

        // Verify Bounded Capacity Invariant: Active leases must never exceed MaxTotal
        verifyCapacity(activeLeases.size(), maxTotal);
        return true;
    }

    public boolean verifyRelease(ResourceItem resource, Thread thread) {
        Long holder = activeLeases.remove(resource.getId());
        boolean itemLevelReleased = resource.release(thread);

        if (holder == null || holder != thread.getId() || !itemLevelReleased) {
            recordViolation(String.format("INVALID RELEASE: Resource #%d released by Thread [%s] but holder was [id=%s]",
                    resource.getId(), thread.getName(), holder));
            return false;
        }
        return true;
    }

    public void removeTrackedLease(ResourceItem resource) {
        if (resource != null) {
            activeLeases.remove(resource.getId());
            resource.forceRelease();
        }
    }

    /**
     * Invariant 2: Bounded Capacity
     * Assert that active leases never exceed maxTotal.
     */
    public boolean verifyCapacity(int activeLeasesCount, int maxTotal) {
        if (activeLeasesCount > maxTotal) {
            recordViolation(String.format("BOUNDED CAPACITY VIOLATION: Active leases (%d) exceeded MaxTotal: %d",
                    activeLeasesCount, maxTotal));
            boundedCapacityPassed.set(false);
            return false;
        }
        return true;
    }

    public int getActiveLeasesCount() {
        return activeLeases.size();
    }

    /**
     * Invariant 3: Deadlock Freedom
     * Scans JVM thread graph for circular wait dependencies.
     */
    public boolean verifyDeadlockFreedom() {
        long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();
        if (deadlockedThreads != null && deadlockedThreads.length > 0) {
            ThreadInfo[] infos = threadMXBean.getThreadInfo(deadlockedThreads);
            StringBuilder sb = new StringBuilder("DEADLOCK DETECTED among threads: ");
            for (ThreadInfo info : infos) {
                if (info != null) {
                    sb.append("[").append(info.getThreadName())
                      .append(" blocked on ").append(info.getLockName())
                      .append(" held by ").append(info.getLockOwnerName()).append("] ");
                }
            }
            recordViolation(sb.toString());
            deadlockFreePassed.set(false);
            return false;
        }
        return true;
    }

    /**
     * Invariant 4: Resource Conservation
     * Upon test completion, all resources must be accounted for:
     * Total Created = Total Destroyed + Idle + Active
     */
    public boolean verifyConservation(int created, int destroyed, int idle, int active) {
        if (created != (destroyed + idle + active)) {
            recordViolation(String.format("RESOURCE CONSERVATION VIOLATION: Created (%d) != Destroyed (%d) + Idle (%d) + Active (%d)",
                    created, destroyed, idle, active));
            resourceConservationPassed.set(false);
            return false;
        }
        return true;
    }

    private void recordViolation(String msg) {
        violationCounter.incrementAndGet();
        violations.add(msg);
        System.err.println("[INVARIANT VIOLATION] " + msg);
    }

    public boolean isMutualExclusionPassed() {
        return mutualExclusionPassed.get();
    }

    public boolean isBoundedCapacityPassed() {
        return boundedCapacityPassed.get();
    }

    public boolean isDeadlockFreePassed() {
        return deadlockFreePassed.get();
    }

    public boolean isResourceConservationPassed() {
        return resourceConservationPassed.get();
    }

    public int getViolationCount() {
        return violationCounter.get();
    }

    public List<String> getViolations() {
        return new ArrayList<>(violations);
    }

    public void reset() {
        mutualExclusionPassed.set(true);
        boundedCapacityPassed.set(true);
        deadlockFreePassed.set(true);
        resourceConservationPassed.set(true);
        violationCounter.set(0);
        violations.clear();
        activeLeases.clear();
    }
}
