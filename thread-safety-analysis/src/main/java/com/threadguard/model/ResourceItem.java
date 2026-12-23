package com.threadguard.model;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Represents a simulated scarce pooled resource (e.g., a Database Connection or Network Socket).
 * Built with explicit thread-affinity assertions to detect Mutual Exclusion violations.
 */
public class ResourceItem {
    private final int id;
    private final long createdAt;
    private final AtomicInteger leaseCount = new AtomicInteger(0);
    private final AtomicReference<Thread> currentHolder = new AtomicReference<>(null);

    public ResourceItem(int id) {
        this.id = id;
        this.createdAt = System.currentTimeMillis();
    }

    public int getId() {
        return id;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public int getLeaseCount() {
        return leaseCount.get();
    }

    public Thread getCurrentHolder() {
        return currentHolder.get();
    }

    /**
     * Claims this resource for the given thread.
     * Enforces the Mutual Exclusion Invariant: A resource cannot be held by more than one thread simultaneously.
     *
     * @param thread The acquiring thread
     * @return true if successfully acquired; false if another thread already holds it (Mutual Exclusion violation!)
     */
    public boolean acquire(Thread thread) {
        boolean acquired = currentHolder.compareAndSet(null, thread);
        if (acquired) {
            leaseCount.incrementAndGet();
        }
        return acquired;
    }

    /**
     * Releases this resource.
     *
     * @param thread The releasing thread
     * @return true if successfully released by the rightful holder; false if released by a non-holder
     */
    public boolean release(Thread thread) {
        return currentHolder.compareAndSet(thread, null);
    }

    /**
     * Force release for invalidation/destruction.
     */
    public void forceRelease() {
        currentHolder.set(null);
    }

    @Override
    public String toString() {
        Thread holder = currentHolder.get();
        return "ResourceItem{" +
                "id=" + id +
                ", holder=" + (holder != null ? holder.getName() : "NONE") +
                ", leases=" + leaseCount.get() +
                '}';
    }
}
