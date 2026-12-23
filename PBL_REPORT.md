# ThreadGuard: Operating Systems Thread Safety & Resource Pool Analysis
## Problem-Based Learning (PBL) Final Project Report

---

### Project Metadata
* **Course:** Operating Systems (CS / Software Engineering)
* **Topic:** Thread Safety, Concurrency Primitives, Synchronization, and Invariant Verification in Resource Pools
* **Target System:** [Apache Commons Pool 2 (v2.13.1)](https://commons.apache.org/proper/commons-pool/)
* **Harness Module:** `thread-safety-analysis` (`com.threadguard`)
* **Technology Stack:** Java 17, Maven, JUnit Jupiter 5, HTML5/CSS3/JavaScript, Chart.js, Server-Sent Events (SSE)

---

## 1. Executive Summary

Resource pooling (managing scarce, expensive resources such as database connections, thread pools, and network sockets) is one of the classic multi-threaded synchronization problems in Operating Systems. If concurrency controls are flawed, a pool will suffer from **race conditions, data corruption, double-allocation, thread starvation, or deadlocks**.

This project provides an end-to-end empirical analysis and real-time visualization suite (**ThreadGuard**) built directly on top of the industry-standard **Apache Commons Pool 2 (`commons-pool2`)** library. 

The project delivers:
1. **Empirical Concurrency Harness (`com.threadguard.engine`)**: Stresses resource pools under heavy concurrent thread contention across 5 distinct OS failure modes.
2. **Real-Time Invariant Verification Engine (`com.threadguard.engine.InvariantChecker`)**: Continuously verifies 4 mathematical invariants (Mutual Exclusion, Bounded Buffer Capacity, Deadlock Freedom, and Conservation of Resources).
3. **Interactive Web Dashboard (`src/main/resources/web/index.html`)**: A real-time web UI featuring an animated worker thread matrix, condition queue telemetry, live throughput charts, and an OS source code inspector powered by Server-Sent Events (SSE).
4. **Automated Evaluation Suite (`com.threadguard.AppTest`)**: 5 automated JUnit 5 tests suitable for instant grading via `mvn test`.

---

## 2. Operating Systems Theoretical Foundations

This project maps core theoretical concepts from Operating Systems directly to practical implementations in `commons-pool2`:

```
+-----------------------------------------------------------------------------------------+
|                               OPERATING SYSTEMS CONCEPTS                                |
+-----------------------------------------------------------------------------------------+
|  1. Bounded Buffer Producer-Consumer  -->  LinkedBlockingDeque (InterruptibleReentrantLock) |
|  2. Condition Queues (await/signal)   -->  Condition notEmpty & Condition notFull       |
|  3. Spurious Wakeups & Guarded Waits  -->  while-loop remaining duration (POOL-418/420) |
|  4. Scheduling Fairness & Starvation  -->  ReentrantLock(fairness) [Fair vs Non-Fair]   |
|  5. Deadlock Detection & Graph Cycles -->  JVM ThreadMXBean Cycle Prober                |
|  6. Race Conditions & Dual Release    -->  Atomic PooledObjectState checks (POOL-419)   |
+-----------------------------------------------------------------------------------------+
```

### 2.1 The Bounded Buffer / Producer-Consumer Problem
In Operating Systems, the bounded buffer problem involves producers adding items to a queue of capacity $M$, and consumers extracting items.
* **Underflow Condition:** If the pool is empty ($N_{idle} = 0$), consumers must block on a condition variable until a resource is returned.
* **Overflow Condition:** If capacity is reached ($N_{active} + N_{idle} = M$), producers must block until capacity is freed.

In Apache Commons Pool, this is implemented in `LinkedBlockingDeque`:
```java
// Bounded Condition Variables in LinkedBlockingDeque
private final InterruptibleReentrantLock lock;
private final Condition notEmpty; // Waiting consumers (borrowObject)
private final Condition notFull;  // Waiting producers (returnObject/addObject)

public E pollFirst(final Duration timeout) throws InterruptedException {
    lock.lockInterruptibly();
    try {
        while ((x = unlinkFirst()) == null) {
            if (remaining.isZero()) return null;
            remaining = notEmpty.await(remaining); // Condition Wait
        }
        return x;
    } finally {
        lock.unlock();
    }
}
```

### 2.2 Spurious Wakeups & Guarded Suspensions
Operating systems specifications (POSIX `pthread_cond_wait` and Java `Object.wait()` / `Condition.await()`) state that a thread sleeping on a condition queue may wake up even without a corresponding `signal()` (a *spurious wakeup*). 
Consequently, threads must always re-evaluate the guard condition inside a `while` loop:
$$\text{while} \ (\neg \text{Condition}) \quad \text{Wait}()$$

In Commons Pool, **POOL-418** and **POOL-420** were critical bugs where the wait loop failed to recompute the remaining duration upon a spurious wakeup, leading to either premature aborts or exceeding configured timeout limits.

### 2.3 Scheduling Fairness vs. Lock Barging
A critical design trade-off in OS concurrency:
* **Non-Fair Lock (Default):** Allows active running threads to "barge in" and acquire a released lock immediately, avoiding context-switch latency. **Trade-off:** High throughput, but high tail latency variance and vulnerability to thread starvation.
* **Fair Lock (FIFO):** Enforces a strict first-in-first-out queue for lock acquisition. **Trade-off:** Low latency variance and starvation-free guarantees, but lower throughput due to frequent thread context switches.

---

## 3. Four Core Invariants Verified

During every execution, ThreadGuard enforces the following 4 formal invariants:

| Invariant | Formal Definition | Failure Meaning |
| :--- | :--- | :--- |
| **1. Mutual Exclusion** | $\forall t_1, t_2, r: (\text{Holds}(t_1, r) \land \text{Holds}(t_2, r)) \implies t_1 = t_2$ | Race condition! Two threads concurrently modified the same scarce resource. |
| **2. Bounded Capacity** | $N_{active} \le M_{\text{maxTotal}}$ | Buffer overrun! More leases were granted simultaneously than allowable pool capacity. |
| **3. Deadlock Freedom** | $\forall t_i, t_j: \text{WaitGraph contains no directed cycle } C$ | System freeze! Coffman's circular wait condition occurred. |
| **4. Resource Conservation** | $N_{\text{created}} = N_{\text{destroyed}} + N_{\text{idle}} + N_{\text{active}}$ | Resource leak! Allocated resources disappeared or failed to be destroyed upon shutdown. |

---

## 4. Test Scenarios Implemented

1. **High-Contention Bounded Buffer (`BOUNDED_BUFFER_CONTENTION`)**:
   * Stresses $N = 25$ threads contending for $M = 5$ resources.
   * Exercises condition variable signaling (`notEmpty.signal()`) and verifies zero mutual exclusion violations.
2. **Fair vs Non-Fair Lock Comparison (`FAIR_VS_NONFAIR_LOCK`)**:
   * Evaluates P50, P95, and P99 latency distribution and throughput differences between FIFO and non-fair lock acquisition.
3. **Timeout & Spurious Wakeup Stress (`SPURIOUS_WAKEUP_TIMEOUT`)**:
   * Exhausts pool slots ($M = 2$, $N = 30$) and tests timed condition waits. Validates that threads timeout cleanly without leaking state or hanging indefinitely.
4. **Concurrent Invalidation Race (`RACE_CONDITION_INVALIDATION`)**:
   * Simulates the **POOL-419** bug where client threads race to call `returnObject()` and `invalidateObject()` on the same instance, testing state transition atomicity.
5. **Deadlock Freedom Probe (`DEADLOCK_STRESS`)**:
   * Competing threads perform nested resource borrows with random delays, actively monitored by JVM `ThreadMXBean` to ensure no circular wait deadlocks arise.

---

## 5. Experimental Results

Executing the automated suite (`mvn test`) produces the following verified results:

```
-------------------------------------------------------
 T E S T S
-------------------------------------------------------
Running com.threadguard.AppTest
Fair Lock Throughput: 245.5 ops/sec (P95 Latency: 88.0 ms)
Non-Fair Lock Throughput: 235.8 ops/sec (P95 Latency: 237.0 ms)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 11.12 s -- in com.threadguard.AppTest

Results:
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Key Observation on Fairness:
* **Non-Fair Lock P95 Latency:** $237.0\text{ ms}$
* **Fair Lock P95 Latency:** $88.0\text{ ms}$ (2.69x improvement in predictable tail latency!)
* **Conclusion:** While non-fair locking can maximize raw burst throughput, fair locking drastically dampens wait-time variance, protecting waiting threads from starvation.

---

## 6. How to Run & Verify

### Option A: Run the Interactive Web Dashboard
Run the provided launcher script:
```bash
./run-dashboard.sh
```
Or specify a custom port:
```bash
./run-dashboard.sh 8080
```
Open your browser at `http://localhost:8080` to:
* Trigger interactive concurrency stress scenarios.
* Watch the live animated **Thread Matrix** (threads pulsing in real-time as they transition between `HOLDING`, `WAITING`, `RETURNING`, `TIMEOUT`).
* Observe the live Invariant Verification Scorecard.
* Inspect the **OS Theory & Source Code Mapping** tab.

### Option B: Run Automated Unit & Invariant Tests
```bash
cd thread-safety-analysis
mvn test
```
All 5 automated tests will execute and verify the concurrency invariants.
