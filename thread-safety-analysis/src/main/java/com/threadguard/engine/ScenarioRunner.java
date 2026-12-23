package com.threadguard.engine;

import com.threadguard.model.*;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Concurrency Execution Engine that runs real-world multi-threaded stress tests
 * on Apache Commons Pool while streaming live telemetry and verifying OS invariants.
 */
public class ScenarioRunner {

    private final ScenarioConfig config;
    private final InvariantChecker invariantChecker;
    private final Consumer<SystemMetrics> metricsConsumer;

    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private final AtomicBoolean stopRequested = new AtomicBoolean(false);

    private GenericObjectPool<ResourceItem> pool;
    private ResourceFactory factory;
    private ExecutorService threadPool;
    private ScheduledExecutorService monitorExecutor;

    // Metrics tracking
    private final AtomicLong totalBorrows = new AtomicLong(0);
    private final AtomicLong totalReturns = new AtomicLong(0);
    private final AtomicLong totalTimeouts = new AtomicLong(0);
    private final AtomicLong totalFailures = new AtomicLong(0);
    private final List<Long> latenciesMs = new CopyOnWriteArrayList<>();
    private final List<String> logRingBuffer = Collections.synchronizedList(new LinkedList<>());
    private final Map<Integer, ThreadSnapshotState> threadStates = new ConcurrentHashMap<>();

    private long startTimeMs;
    private long endTimeMs;

    public ScenarioRunner(ScenarioConfig config, InvariantChecker invariantChecker, Consumer<SystemMetrics> metricsConsumer) {
        this.config = config;
        this.invariantChecker = invariantChecker;
        this.metricsConsumer = metricsConsumer;
    }

    private static class ThreadSnapshotState {
        int index;
        String name;
        volatile String state = "IDLE";
        volatile int currentResourceId = -1;
        final AtomicLong completedOps = new AtomicLong(0);
        volatile long lastLatencyMs = 0;

        ThreadSnapshotState(int index, String name) {
            this.index = index;
            this.name = name;
        }

        ThreadSnapshot toSnapshot() {
            return new ThreadSnapshot(index, name, state, currentResourceId, completedOps.get(), lastLatencyMs);
        }
    }

    public boolean isRunning() {
        return isRunning.get();
    }

    public ScenarioResult execute() {
        if (!isRunning.compareAndSet(false, true)) {
            throw new IllegalStateException("Scenario is already running");
        }

        stopRequested.set(false);
        invariantChecker.reset();
        latenciesMs.clear();
        logRingBuffer.clear();
        threadStates.clear();

        appendLog(String.format("Starting scenario [%s] with %d threads, capacity=%d, fairLock=%s",
                config.getScenarioType().getTitle(), config.getNumThreads(), config.getPoolCapacity(), config.isFairLock()));

        try {
            // 1. Configure Apache Commons Pool GenericObjectPool
            factory = new ResourceFactory();
            GenericObjectPoolConfig<ResourceItem> poolConfig = new GenericObjectPoolConfig<>();
            poolConfig.setMaxTotal(config.getPoolCapacity());
            poolConfig.setMaxIdle(config.getPoolCapacity());
            poolConfig.setMinIdle(0);
            poolConfig.setBlockWhenExhausted(config.isBlockWhenExhausted());
            poolConfig.setMaxWait(Duration.ofMillis(config.getMaxWaitMs()));
            poolConfig.setFairness(config.isFairLock());
            poolConfig.setTestOnBorrow(true);
            poolConfig.setTestOnReturn(true);

            pool = new GenericObjectPool<>(factory, poolConfig);

            startTimeMs = System.currentTimeMillis();

            // 2. Initialize Worker Threads
            for (int i = 0; i < config.getNumThreads(); i++) {
                threadStates.put(i, new ThreadSnapshotState(i, "Worker-" + (i + 1)));
            }

            threadPool = Executors.newFixedThreadPool(config.getNumThreads());
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(config.getNumThreads());

            // 3. Start Telemetry Monitor Thread (updates every 100ms)
            monitorExecutor = Executors.newSingleThreadScheduledExecutor();
            monitorExecutor.scheduleAtFixedRate(this::broadcastMetrics, 50, 100, TimeUnit.MILLISECONDS);

            // 4. Submit Worker Tasks according to scenario type
            for (int i = 0; i < config.getNumThreads(); i++) {
                final int threadIndex = i;
                threadPool.submit(() -> {
                    ThreadSnapshotState state = threadStates.get(threadIndex);
                    try {
                        startLatch.await(); // Synchronized release for simultaneous contention
                        runWorkerLogic(threadIndex, state);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        state.state = "INTERRUPTED";
                    } finally {
                        state.state = "COMPLETED";
                        doneLatch.countDown();
                    }
                });
            }

            // Release the hounds!
            startLatch.countDown();

            try {
                doneLatch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            endTimeMs = System.currentTimeMillis();

            // 5. Cleanup and Invariant Verification
            if (monitorExecutor != null) {
                monitorExecutor.shutdown();
            }
            if (threadPool != null) {
                threadPool.shutdown();
            }

            // Drain / close pool
            if (pool != null && !pool.isClosed()) {
                pool.close();
            }

            // Check resource conservation invariant
            invariantChecker.verifyConservation(factory.getCreatedCount(), factory.getDestroyedCount(), pool.getNumIdle(), pool.getNumActive());
            invariantChecker.verifyDeadlockFreedom();

            appendLog(String.format("Scenario completed in %d ms. Total operations: %d", (endTimeMs - startTimeMs), totalBorrows.get()));

            return buildResult();
        } finally {
            isRunning.set(false);
            if (monitorExecutor != null && !monitorExecutor.isShutdown()) {
                monitorExecutor.shutdown();
            }
            if (threadPool != null && !threadPool.isShutdown()) {
                threadPool.shutdown();
            }
            if (pool != null && !pool.isClosed()) {
                pool.close();
            }
            broadcastMetrics();
        }
    }

    private void runWorkerLogic(int threadIndex, ThreadSnapshotState state) {
        ScenarioType type = config.getScenarioType();

        for (int iter = 0; iter < config.getIterationsPerThread(); iter++) {
            if (stopRequested.get()) break;

            switch (type) {
                case BOUNDED_BUFFER_CONTENTION:
                case FAIR_VS_NONFAIR_LOCK:
                    executeBorrowReturnCycle(threadIndex, state, iter);
                    break;
                case SPURIOUS_WAKEUP_TIMEOUT:
                    executeTimeoutCycle(threadIndex, state, iter);
                    break;
                case RACE_CONDITION_INVALIDATION:
                    executeRaceInvalidationCycle(threadIndex, state, iter);
                    break;
                case DEADLOCK_STRESS:
                    executeDeadlockStressCycle(threadIndex, state, iter);
                    break;
            }
        }
    }

    private void executeBorrowReturnCycle(int threadIndex, ThreadSnapshotState state, int iter) {
        state.state = "WAITING";
        long start = System.nanoTime();
        ResourceItem resource = null;

        try {
            resource = pool.borrowObject();
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            latenciesMs.add(latencyMs);
            state.lastLatencyMs = latencyMs;
            totalBorrows.incrementAndGet();

            state.state = "HOLDING";
            state.currentResourceId = resource.getId();

            // Verify Mutual Exclusion & Bounded Capacity Invariants
            boolean acquired = invariantChecker.verifyAcquire(resource, Thread.currentThread(), config.getPoolCapacity());

            if (iter % 5 == 0) {
                appendLog(String.format("[%s] borrowed Res #%d in %d ms", state.name, resource.getId(), latencyMs));
            }

            // Simulate critical section work
            if (config.getHoldDurationMs() > 0) {
                Thread.sleep(config.getHoldDurationMs());
            }

            // Verify Release
            invariantChecker.verifyRelease(resource, Thread.currentThread());
            state.state = "RETURNING";

            pool.returnObject(resource);
            totalReturns.incrementAndGet();
            state.completedOps.incrementAndGet();
            state.currentResourceId = -1;
            state.state = "IDLE";

        } catch (NoSuchElementException e) {
            totalTimeouts.incrementAndGet();
            state.state = "TIMEOUT";
        } catch (Exception e) {
            totalFailures.incrementAndGet();
            state.state = "ERROR";
            appendLog(String.format("[%s] error: %s", state.name, e.getMessage()));
            if (resource != null) {
                try {
                    invariantChecker.removeTrackedLease(resource);
                    pool.invalidateObject(resource);
                } catch (Exception ignored) {}
            }
        }
    }

    private void executeTimeoutCycle(int threadIndex, ThreadSnapshotState state, int iter) {
        state.state = "WAITING";
        long start = System.nanoTime();
        ResourceItem resource = null;

        try {
            resource = pool.borrowObject();
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            latenciesMs.add(latencyMs);
            state.lastLatencyMs = latencyMs;
            totalBorrows.incrementAndGet();

            state.state = "HOLDING";
            state.currentResourceId = resource.getId();
            invariantChecker.verifyAcquire(resource, Thread.currentThread(), config.getPoolCapacity());

            Thread.sleep(config.getHoldDurationMs());

            invariantChecker.verifyRelease(resource, Thread.currentThread());
            state.state = "RETURNING";
            pool.returnObject(resource);
            totalReturns.incrementAndGet();
            state.completedOps.incrementAndGet();
            state.currentResourceId = -1;
            state.state = "IDLE";

        } catch (NoSuchElementException e) {
            long waitMs = (System.nanoTime() - start) / 1_000_000;
            totalTimeouts.incrementAndGet();
            state.state = "TIMEOUT";
            appendLog(String.format("[%s] timed out after %d ms (expected ~%d ms)", state.name, waitMs, config.getMaxWaitMs()));
            state.completedOps.incrementAndGet();
            try { Thread.sleep(20); } catch (InterruptedException ignored) {}
        } catch (Exception e) {
            totalFailures.incrementAndGet();
            state.state = "ERROR";
        }
    }

    private void executeRaceInvalidationCycle(int threadIndex, ThreadSnapshotState state, int iter) {
        state.state = "WAITING";
        try {
            ResourceItem resource = pool.borrowObject();
            totalBorrows.incrementAndGet();
            state.state = "HOLDING";
            state.currentResourceId = resource.getId();
            invariantChecker.verifyAcquire(resource, Thread.currentThread(), config.getPoolCapacity());

            // Simulate race: client thread tries to return while another thread or condition invalidates it
            boolean raceToInvalidate = (iter % 3 == 0);
            invariantChecker.verifyRelease(resource, Thread.currentThread());

            if (raceToInvalidate) {
                state.state = "INVALIDATING";
                pool.invalidateObject(resource);
                appendLog(String.format("[%s] race-invalidated Res #%d cleanly", state.name, resource.getId()));
            } else {
                state.state = "RETURNING";
                pool.returnObject(resource);
                totalReturns.incrementAndGet();
            }

            state.completedOps.incrementAndGet();
            state.currentResourceId = -1;
            state.state = "IDLE";
        } catch (Exception e) {
            totalFailures.incrementAndGet();
            state.state = "ERROR";
        }
    }

    private void executeDeadlockStressCycle(int threadIndex, ThreadSnapshotState state, int iter) {
        state.state = "WAITING";
        ResourceItem res1 = null;
        ResourceItem res2 = null;

        try {
            res1 = pool.borrowObject();
            totalBorrows.incrementAndGet();
            state.state = "HOLDING_1";
            state.currentResourceId = res1.getId();
            invariantChecker.verifyAcquire(res1, Thread.currentThread(), config.getPoolCapacity());

            Thread.sleep(10);

            // Nested acquire of a 2nd resource (classic dining philosophers / nested resource request)
            res2 = pool.borrowObject();
            totalBorrows.incrementAndGet();
            state.state = "HOLDING_BOTH";
            invariantChecker.verifyAcquire(res2, Thread.currentThread(), config.getPoolCapacity());

            Thread.sleep(config.getHoldDurationMs());

            // Release both
            invariantChecker.verifyRelease(res2, Thread.currentThread());
            pool.returnObject(res2);
            totalReturns.incrementAndGet();

            invariantChecker.verifyRelease(res1, Thread.currentThread());
            pool.returnObject(res1);
            totalReturns.incrementAndGet();

            state.completedOps.incrementAndGet();
            state.currentResourceId = -1;
            state.state = "IDLE";

        } catch (NoSuchElementException e) {
            totalTimeouts.incrementAndGet();
            state.state = "TIMEOUT";
            if (res1 != null) {
                try {
                    invariantChecker.verifyRelease(res1, Thread.currentThread());
                    pool.returnObject(res1);
                    totalReturns.incrementAndGet();
                } catch (Exception ignored) {}
            }
        } catch (Exception e) {
            totalFailures.incrementAndGet();
            state.state = "ERROR";
        }
    }

    private void broadcastMetrics() {
        if (metricsConsumer == null) return;

        try {
            SystemMetrics m = new SystemMetrics();
            m.setScenarioName(config.getScenarioType().getTitle());
            m.setStatus(isRunning.get() ? "RUNNING" : "COMPLETED");

            long elapsed = System.currentTimeMillis() - (startTimeMs > 0 ? startTimeMs : System.currentTimeMillis());
            m.setElapsedMillis(elapsed);

            long targetTotalOps = (long) config.getNumThreads() * config.getIterationsPerThread();
            long completed = totalBorrows.get() + totalTimeouts.get();
            double progress = targetTotalOps > 0 ? Math.min(100.0, (completed * 100.0) / targetTotalOps) : 0.0;
            m.setProgressPercent(Math.round(progress * 10.0) / 10.0);

            if (pool != null && !pool.isClosed()) {
                m.setActiveObjects(pool.getNumActive());
                m.setIdleObjects(pool.getNumIdle());
                m.setMaxTotal(pool.getMaxTotal());
                m.setWaitQueueLength(pool.getNumWaiters());
            }

            if (factory != null) {
                m.setTotalCreated(factory.getCreatedCount());
                m.setTotalDestroyed(factory.getDestroyedCount());
            }

            m.setTotalBorrows(totalBorrows.get());
            m.setTotalReturns(totalReturns.get());
            m.setTotalTimeouts(totalTimeouts.get());
            m.setTotalFailures(totalFailures.get());

            double elapsedSeconds = Math.max(0.001, elapsed / 1000.0);
            double throughput = Math.round((totalBorrows.get() / elapsedSeconds) * 10.0) / 10.0;
            m.setCurrentThroughputOpsPerSec(throughput);

            // Check deadlocks periodically
            invariantChecker.verifyDeadlockFreedom();

            m.setMutualExclusionPassed(invariantChecker.isMutualExclusionPassed());
            m.setBoundedCapacityPassed(invariantChecker.isBoundedCapacityPassed());
            m.setDeadlockFreePassed(invariantChecker.isDeadlockFreePassed());
            m.setResourceConservationPassed(invariantChecker.isResourceConservationPassed());
            m.setTotalViolations(invariantChecker.getViolationCount());
            m.setRecentViolations(invariantChecker.getViolations());

            // Thread visualizer snapshots
            List<ThreadSnapshot> snapshots = new ArrayList<>();
            for (ThreadSnapshotState s : threadStates.values()) {
                snapshots.add(s.toSnapshot());
            }
            snapshots.sort(Comparator.comparingInt(ThreadSnapshot::getThreadIndex));
            m.setThreadSnapshots(snapshots);

            // Logs
            synchronized (logRingBuffer) {
                m.setLogs(new ArrayList<>(logRingBuffer));
            }

            metricsConsumer.accept(m);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private void appendLog(String message) {
        String logEntry = String.format("[%tT] %s", new Date(), message);
        synchronized (logRingBuffer) {
            if (logRingBuffer.size() >= 30) {
                logRingBuffer.remove(0);
            }
            logRingBuffer.add(logEntry);
        }
    }

    public void stop() {
        stopRequested.set(true);
        if (threadPool != null) {
            threadPool.shutdownNow();
        }
        appendLog("Stop requested by user.");
    }

    private ScenarioResult buildResult() {
        long totalDuration = Math.max(1, endTimeMs - startTimeMs);
        long ops = totalBorrows.get();
        double throughput = (ops * 1000.0) / totalDuration;

        List<Long> sorted = new ArrayList<>(latenciesMs);
        Collections.sort(sorted);

        double p50 = sorted.isEmpty() ? 0 : percentile(sorted, 50);
        double p95 = sorted.isEmpty() ? 0 : percentile(sorted, 95);
        double p99 = sorted.isEmpty() ? 0 : percentile(sorted, 99);
        double max = sorted.isEmpty() ? 0 : sorted.get(sorted.size() - 1);

        return new ScenarioResult(
                UUID.randomUUID().toString(),
                config.getScenarioType().getTitle(),
                System.currentTimeMillis(),
                config,
                totalDuration,
                ops,
                Math.round(throughput * 10.0) / 10.0,
                p50, p95, p99, max,
                invariantChecker.isMutualExclusionPassed(),
                invariantChecker.isBoundedCapacityPassed(),
                invariantChecker.isDeadlockFreePassed(),
                invariantChecker.isResourceConservationPassed(),
                invariantChecker.getViolations()
        );
    }

    private double percentile(List<Long> values, double pct) {
        if (values.isEmpty()) return 0;
        int index = (int) Math.ceil((pct / 100.0) * values.size()) - 1;
        index = Math.max(0, Math.min(index, values.size() - 1));
        return values.get(index);
    }
}
