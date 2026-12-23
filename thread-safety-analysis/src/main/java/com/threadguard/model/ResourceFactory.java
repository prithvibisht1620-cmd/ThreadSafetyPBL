package com.threadguard.model;

import org.apache.commons.pool2.PooledObject;
import org.apache.commons.pool2.PooledObjectFactory;
import org.apache.commons.pool2.impl.DefaultPooledObject;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Factory for creating, validating, and destroying pooled ResourceItems.
 * Maintains atomic lifecycle metrics to verify the Resource Conservation Invariant.
 */
public class ResourceFactory implements PooledObjectFactory<ResourceItem> {

    private final AtomicInteger idGenerator = new AtomicInteger(1);
    private final AtomicInteger createdCount = new AtomicInteger(0);
    private final AtomicInteger destroyedCount = new AtomicInteger(0);
    private final AtomicInteger activatedCount = new AtomicInteger(0);
    private final AtomicInteger passivatedCount = new AtomicInteger(0);
    private final AtomicInteger validatedCount = new AtomicInteger(0);

    private final long simulatedCreationLatencyMs;
    private volatile boolean failValidation = false;

    public ResourceFactory() {
        this(0);
    }

    public ResourceFactory(long simulatedCreationLatencyMs) {
        this.simulatedCreationLatencyMs = simulatedCreationLatencyMs;
    }

    public void setFailValidation(boolean fail) {
        this.failValidation = fail;
    }

    @Override
    public PooledObject<ResourceItem> makeObject() throws Exception {
        if (simulatedCreationLatencyMs > 0) {
            Thread.sleep(simulatedCreationLatencyMs);
        }
        int id = idGenerator.getAndIncrement();
        ResourceItem item = new ResourceItem(id);
        createdCount.incrementAndGet();
        return new DefaultPooledObject<>(item);
    }

    @Override
    public void destroyObject(PooledObject<ResourceItem> p) throws Exception {
        if (p != null && p.getObject() != null) {
            p.getObject().forceRelease();
        }
        destroyedCount.incrementAndGet();
    }

    @Override
    public boolean validateObject(PooledObject<ResourceItem> p) {
        validatedCount.incrementAndGet();
        return !failValidation && p != null && p.getObject() != null;
    }

    @Override
    public void activateObject(PooledObject<ResourceItem> p) throws Exception {
        activatedCount.incrementAndGet();
    }

    @Override
    public void passivateObject(PooledObject<ResourceItem> p) throws Exception {
        passivatedCount.incrementAndGet();
    }

    public int getCreatedCount() {
        return createdCount.get();
    }

    public int getDestroyedCount() {
        return destroyedCount.get();
    }

    public int getActivatedCount() {
        return activatedCount.get();
    }

    public int getPassivatedCount() {
        return passivatedCount.get();
    }

    public int getValidatedCount() {
        return validatedCount.get();
    }
}
