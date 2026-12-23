# ThreadGuard: Operating Systems Thread Safety & Resource Pool Analysis (PBL)

An end-to-end Operating Systems Problem-Based Learning (PBL) project analyzing **Thread Safety, Synchronization Primitives, Condition Queues, and Deadlock Freedom** on [Apache Commons Pool 2 (v2.13.1)](https://commons.apache.org/proper/commons-pool/).

---

## 🚀 Quick Start

### Prerequisites
* **Java 17+** (verified with OpenJDK 17)
* **Maven 3.8+**

### 1. Launch the Real-Time Web Dashboard
Run the launcher script from the repository root:
```bash
./run-dashboard.sh
```
Or with a custom port:
```bash
./run-dashboard.sh 8080
```
Open your browser at **[http://localhost:8080](http://localhost:8080)**.

From the web UI, you can:
* ⚡ Select and run any of the 5 OS concurrency stress scenarios.
* 🧵 Watch the **Worker Thread Matrix** update in real-time (threads pulsing dynamically between `HOLDING`, `WAITING`, `RETURNING`, `TIMEOUT`, and `IDLE`).
* 🏊 View live pool telemetry (Active leases vs Idle in `LinkedBlockingDeque` vs Condition Queue waiters).
* 📈 Monitor rolling throughput (operations/second) via Chart.js.
* 🛡️ Verify real-time status of all 4 Operating Systems invariants.
* 📖 Inspect the **OS Theory & Source Code Mapping** tab.
* 📊 Compare latency percentiles (P50, P95, P99) and fairness benchmarks.

### 2. Run Automated Verification Tests
To run the automated evaluation suite for grading or CI:
```bash
cd thread-safety-analysis
mvn test
```
All 5 automated tests verify concurrency invariants under heavy contention and complete with zero failures.

---

## 📁 Repository Structure

```
ThreadSafetyPBL/
├── run-dashboard.sh                        # One-click launcher for the Web Dashboard
├── README.md                               # Project overview and instructions
├── PBL_REPORT.md                           # Full academic report, theory & evaluation
├── commons-pool/                           # Target open-source library (v2.13.1)
└── thread-safety-analysis/                 # Analysis Harness & Verification Suite
    ├── pom.xml                             # Dependencies: commons-pool2, Gson, JUnit 5
    └── src/
        ├── main/
        │   ├── java/com/threadguard/
        │   │   ├── App.java                # Web Server & CLI entry point
        │   │   ├── model/                  # Domain models (ResourceItem, Metrics, ThreadSnapshots)
        │   │   ├── engine/                 # InvariantChecker, ScenarioRunner, ScenarioRegistry
        │   │   └── web/                    # SimpleWebServer (REST & Server-Sent Events SSE)
        │   └── resources/web/
        │       └── index.html              # Modern, responsive single-page Web Dashboard
        └── test/
            └── java/com/threadguard/
                └── AppTest.java            # Automated JUnit 5 Verification Suite
```

---

## 🔬 Core OS Invariants Verified

| Invariant | Formal Definition | Description |
| :--- | :--- | :--- |
| **1. Mutual Exclusion** | $\forall t_1, t_2, r: (\text{Holds}(t_1, r) \land \text{Holds}(t_2, r)) \implies t_1 = t_2$ | Prevents duplicate leases / race conditions on shared scarce resources. |
| **2. Bounded Capacity** | $N_{\text{active}} \le M_{\text{maxTotal}}$ | Ensures condition variables (`notFull`) prevent pool over-allocation. |
| **3. Deadlock Freedom** | $\text{Cycles}(\text{WaitForGraph}) = \emptyset$ | Proves absence of circular wait deadlocks via `ThreadMXBean`. |
| **4. Resource Conservation** | $N_{\text{created}} = N_{\text{destroyed}} + N_{\text{idle}} + N_{\text{active}}$ | Verifies that all allocated resources are cleanly reclaimed without leaks. |

---

## 🧪 The 5 Scenarios Implemented

1. **High-Contention Bounded Buffer (`BOUNDED_BUFFER_CONTENTION`)**: Stresses $N = 25$ threads contending for $M = 5$ resources; tests condition queues (`Condition.await()` / `signal()`).
2. **Fair vs. Non-Fair Lock Comparison (`FAIR_VS_NONFAIR_LOCK`)**: Evaluates throughput vs. starvation in `InterruptibleReentrantLock`. Fair locks deliver predictable tail latency (P95: 88ms vs. 237ms for Non-Fair).
3. **Timeout & Spurious Wakeup Guard (`SPURIOUS_WAKEUP_TIMEOUT`)**: Forces pool exhaustion and verifies guarded while-loop timeouts (referencing **POOL-418** / **POOL-420**).
4. **Concurrent Invalidation Race (`RACE_CONDITION_INVALIDATION`)**: Stress-tests simultaneous `returnObject()` and `invalidateObject()` calls (referencing **POOL-419**).
5. **Deadlock Freedom Probe (`DEADLOCK_STRESS`)**: Performs nested resource requests across concurrent threads, verifying that no circular wait locks occur.

---

## 📄 Academic Report
For in-depth theoretical derivations, source code mappings, and experimental benchmarks, read **[PBL_REPORT.md](PBL_REPORT.md)**.
