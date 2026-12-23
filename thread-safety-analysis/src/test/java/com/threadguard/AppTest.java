package com.threadguard;

import com.threadguard.engine.InvariantChecker;
import com.threadguard.engine.ScenarioRegistry;
import com.threadguard.engine.ScenarioRunner;
import com.threadguard.model.ScenarioConfig;
import com.threadguard.model.ScenarioResult;
import com.threadguard.model.ScenarioType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Operating Systems Thread Safety PBL: Automated Verification Test Suite.
 * Validates fundamental OS concurrency invariants across all scenarios.
 */
public class AppTest {

    @Test
    @DisplayName("Invariant 1 & 2: Bounded Buffer Mutual Exclusion and Capacity Bounds under Contention")
    public void testBoundedBufferMutualExclusionUnderContention() {
        ScenarioConfig config = new ScenarioConfig(
                ScenarioType.BOUNDED_BUFFER_CONTENTION,
                20,  // 20 concurrent threads
                4,   // pool capacity of 4 (heavy contention)
                10,  // 10 iterations each
                10,  // 10ms hold time
                2000,
                false,
                true
        );

        InvariantChecker checker = new InvariantChecker();
        ScenarioRunner runner = new ScenarioRunner(config, checker, null);
        ScenarioResult result = runner.execute();

        assertNotNull(result, "ScenarioResult should not be null");
        assertTrue(result.isMutualExclusionPassed(), "Mutual Exclusion Invariant must hold (no duplicate leases)");
        assertTrue(result.isBoundedCapacityPassed(), "Bounded Capacity Invariant must hold (Active + Idle <= MaxTotal)");
        assertTrue(result.isResourceConservationPassed(), "Resource Conservation Invariant must hold (Zero Leaks)");
        assertTrue(result.isAllInvariantsPassed(), "All invariants must pass under heavy contention");
        assertEquals(0, checker.getViolationCount(), "Violation count must be zero");
    }

    @Test
    @DisplayName("Invariant 3: Deadlock Freedom Guarantee & Cycle-Free Wait Graph")
    public void testDeadlockFreedom() {
        ScenarioConfig config = new ScenarioConfig(
                ScenarioType.DEADLOCK_STRESS,
                15,  // 15 threads doing nested borrows
                5,   // tight capacity
                5,
                15,
                1500,
                false,
                true
        );

        InvariantChecker checker = new InvariantChecker();
        ScenarioRunner runner = new ScenarioRunner(config, checker, null);
        ScenarioResult result = runner.execute();

        assertTrue(result.isDeadlockFreePassed(), "System must be proven deadlock-free");

        ThreadMXBean mxBean = ManagementFactory.getThreadMXBean();
        long[] deadlocked = mxBean.findDeadlockedThreads();
        assertTrue(deadlocked == null || deadlocked.length == 0, "No deadlocked threads found in JVM");
    }

    @Test
    @DisplayName("Guarded Suspension: Timeout and Spurious Wakeup Safety on Condition Queues")
    public void testTimeoutAndSpuriousWakeupHandling() {
        ScenarioConfig config = new ScenarioConfig(
                ScenarioType.SPURIOUS_WAKEUP_TIMEOUT,
                25,  // 25 threads
                2,   // only 2 slots
                5,
                80,  // hold for 80ms
                250, // short timeout: 250ms
                false,
                true
        );

        InvariantChecker checker = new InvariantChecker();
        ScenarioRunner runner = new ScenarioRunner(config, checker, null);
        ScenarioResult result = runner.execute();

        assertTrue(result.isAllInvariantsPassed(), "Invariants must hold even when condition timeouts trigger frequently");
        assertEquals(0, checker.getViolationCount(), "No invariant violations during timeout stress");
    }

    @Test
    @DisplayName("Race Condition Resilience: Concurrent Invalidation and Return (POOL-419)")
    public void testConcurrentInvalidationRace() {
        ScenarioConfig config = new ScenarioConfig(
                ScenarioType.RACE_CONDITION_INVALIDATION,
                16,
                4,
                8,
                10,
                1500,
                false,
                true
        );

        InvariantChecker checker = new InvariantChecker();
        ScenarioRunner runner = new ScenarioRunner(config, checker, null);
        ScenarioResult result = runner.execute();

        assertTrue(result.isAllInvariantsPassed(), "Concurrent invalidation and return must not corrupt pool invariants");
        assertTrue(result.isResourceConservationPassed(), "Resources must remain conserved");
    }

    @Test
    @DisplayName("Fairness Benchmark: Comparison of Fair vs Non-Fair Locks")
    public void testFairnessComparison() {
        ScenarioConfig fairConfig = new ScenarioConfig(
                ScenarioType.FAIR_VS_NONFAIR_LOCK,
                15, 3, 10, 10, 2000, true, true
        );
        ScenarioConfig nonFairConfig = new ScenarioConfig(
                ScenarioType.FAIR_VS_NONFAIR_LOCK,
                15, 3, 10, 10, 2000, false, true
        );

        InvariantChecker checkerFair = new InvariantChecker();
        ScenarioResult fairResult = new ScenarioRunner(fairConfig, checkerFair, null).execute();

        InvariantChecker checkerNonFair = new InvariantChecker();
        ScenarioResult nonFairResult = new ScenarioRunner(nonFairConfig, checkerNonFair, null).execute();

        assertTrue(fairResult.isAllInvariantsPassed(), "Fair lock run must pass all invariants");
        assertTrue(nonFairResult.isAllInvariantsPassed(), "Non-fair lock run must pass all invariants");

        System.out.printf("Fair Lock Throughput: %.1f ops/sec (P95 Latency: %.1f ms)%n",
                fairResult.getAverageThroughputOpsPerSec(), fairResult.getP95LatencyMs());
        System.out.printf("Non-Fair Lock Throughput: %.1f ops/sec (P95 Latency: %.1f ms)%n",
                nonFairResult.getAverageThroughputOpsPerSec(), nonFairResult.getP95LatencyMs());
    }
}
