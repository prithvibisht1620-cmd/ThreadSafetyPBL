package com.threadguard.engine;

import com.threadguard.model.ScenarioConfig;
import com.threadguard.model.ScenarioType;

import java.util.*;

/**
 * Registry containing definitions, configurations, and OS educational mappings for each scenario.
 */
public class ScenarioRegistry {

    public static class ScenarioDefinition {
        private final ScenarioType type;
        private final String name;
        private final String summary;
        private final String osConcept;
        private final String commonsPoolMechanism;
        private final ScenarioConfig defaultConfig;

        public ScenarioDefinition(ScenarioType type, String name, String summary,
                                  String osConcept, String commonsPoolMechanism,
                                  ScenarioConfig defaultConfig) {
            this.type = type;
            this.name = name;
            this.summary = summary;
            this.osConcept = osConcept;
            this.commonsPoolMechanism = commonsPoolMechanism;
            this.defaultConfig = defaultConfig;
        }

        public ScenarioType getType() { return type; }
        public String getName() { return name; }
        public String getSummary() { return summary; }
        public String getOsConcept() { return osConcept; }
        public String getCommonsPoolMechanism() { return commonsPoolMechanism; }
        public ScenarioConfig getDefaultConfig() { return defaultConfig; }
    }

    private static final Map<ScenarioType, ScenarioDefinition> DEFINITIONS = new LinkedHashMap<>();

    static {
        DEFINITIONS.put(ScenarioType.BOUNDED_BUFFER_CONTENTION, new ScenarioDefinition(
                ScenarioType.BOUNDED_BUFFER_CONTENTION,
                "High-Contention Bounded Buffer",
                "Stress-tests producer-consumer threads contending for scarce pool slots. Verifies that condition variables prevent buffer overruns and mutual exclusion holds.",
                "Classical Bounded Buffer Problem, Monitors, Condition Queues (notEmpty / notFull), Mutual Exclusion.",
                "LinkedBlockingDeque using InterruptibleReentrantLock with Condition notEmpty and notFull. borrowObject() awaits notEmpty; returnObject() signals notEmpty.",
                new ScenarioConfig(ScenarioType.BOUNDED_BUFFER_CONTENTION, 25, 5, 20, 25, 2000, false, true)
        ));

        DEFINITIONS.put(ScenarioType.FAIR_VS_NONFAIR_LOCK, new ScenarioDefinition(
                ScenarioType.FAIR_VS_NONFAIR_LOCK,
                "Fair vs Non-Fair Lock Benchmark",
                "Analyzes throughput vs thread starvation. Compares whether FIFO lock granting preserves low wait-time variance at the expense of lock-handoff overhead.",
                "Thread Starvation, FIFO Thread Scheduling, Barging / Lock Handoff Latency, Scheduling Fairness.",
                "GenericObjectPoolConfig.setFairness(true/false) configuring the underlying InterruptibleReentrantLock in LinkedBlockingDeque.",
                new ScenarioConfig(ScenarioType.FAIR_VS_NONFAIR_LOCK, 20, 4, 15, 20, 3000, true, true)
        ));

        DEFINITIONS.put(ScenarioType.SPURIOUS_WAKEUP_TIMEOUT, new ScenarioDefinition(
                ScenarioType.SPURIOUS_WAKEUP_TIMEOUT,
                "Timeout & Spurious Wakeup Guard",
                "Forces pool exhaustion so threads block on maxWaitDuration. Verifies that wait loops handle spurious wakeups and calculate remaining durations correctly (POOL-418/POOL-420).",
                "Spurious Wakeups, Condition.awaitNanos() / wait(timeout), Guarded Suspensions, Timed Blocking States.",
                "GenericObjectPool.borrowObject() remaining duration recomputation in a while-loop when exhausted; avoids premature or delayed wakeups.",
                new ScenarioConfig(ScenarioType.SPURIOUS_WAKEUP_TIMEOUT, 30, 2, 10, 150, 400, false, true)
        ));

        DEFINITIONS.put(ScenarioType.RACE_CONDITION_INVALIDATION, new ScenarioDefinition(
                ScenarioType.RACE_CONDITION_INVALIDATION,
                "Concurrent Invalidation Race Stress",
                "Simulates the critical bug in POOL-419: concurrent client threads attempting to return and invalidate the exact same pooled resource simultaneously.",
                "Race Conditions, Critical Section Integrity, Atomic State Transitions, CAS (Compare-And-Swap).",
                "PooledObjectState transitions (ALLOCATED -> INVALID / RETURNING) protected by internal locks to prevent dual release and corrupted pool counters.",
                new ScenarioConfig(ScenarioType.RACE_CONDITION_INVALIDATION, 20, 5, 12, 15, 1500, false, true)
        ));

        DEFINITIONS.put(ScenarioType.DEADLOCK_STRESS, new ScenarioDefinition(
                ScenarioType.DEADLOCK_STRESS,
                "Deadlock Freedom & Circular Wait Probe",
                "Threads acquire multiple pooled resources sequentially in varying orders under tight capacity, proving absence of circular wait deadlocks.",
                "Coffman's 4 Deadlock Conditions (Circular Wait, Hold & Wait, No Preemption, Mutual Exclusion), Wait-For Graph Analysis.",
                "Hierarchical lock acquisition (makeObjectCountLock, evictionLock, pool deque lock) without circular dependencies; monitored via JVM ThreadMXBean.",
                new ScenarioConfig(ScenarioType.DEADLOCK_STRESS, 15, 6, 8, 30, 1500, false, true)
        ));
    }

    public static List<ScenarioDefinition> getAllDefinitions() {
        return new ArrayList<>(DEFINITIONS.values());
    }

    public static ScenarioDefinition getDefinition(ScenarioType type) {
        return DEFINITIONS.get(type);
    }
}
