package com.threadguard.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.threadguard.engine.InvariantChecker;
import com.threadguard.engine.ScenarioRegistry;
import com.threadguard.engine.ScenarioRunner;
import com.threadguard.model.ScenarioConfig;
import com.threadguard.model.ScenarioResult;
import com.threadguard.model.ScenarioType;
import com.threadguard.model.SystemMetrics;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Embedded HTTP Server & Real-Time SSE Event Streamer for ThreadGuard Dashboard.
 */
public class SimpleWebServer {

    private final int port;
    private HttpServer server;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private final List<ScenarioResult> history = new CopyOnWriteArrayList<>();
    private final List<OutputStream> sseClients = new CopyOnWriteArrayList<>();

    private volatile ScenarioRunner currentRunner;
    private volatile SystemMetrics latestMetrics = new SystemMetrics();
    private final ExecutorService runnerExecutor = Executors.newSingleThreadExecutor();

    public SimpleWebServer(int port) {
        this.port = port;
        this.latestMetrics.setStatus("IDLE");
        this.latestMetrics.setScenarioName("None");
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);

        // Static files (Web UI)
        server.createContext("/", new StaticFileHandler());

        // REST Endpoints
        server.createContext("/api/scenarios", this::handleScenarios);
        server.createContext("/api/run", this::handleRun);
        server.createContext("/api/stop", this::handleStop);
        server.createContext("/api/status", this::handleStatus);
        server.createContext("/api/history", this::handleHistory);
        server.createContext("/api/os-mapping", this::handleOsMapping);

        // SSE Real-Time Stream
        server.createContext("/api/stream", this::handleSseStream);

        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("=================================================================");
        System.out.println(" ThreadGuard OS Thread Safety Dashboard running on:");
        System.out.println(" http://localhost:" + port);
        System.out.println("=================================================================");
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
        runnerExecutor.shutdownNow();
    }

    private void handleScenarios(HttpExchange exchange) throws IOException {
        if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            String json = gson.toJson(ScenarioRegistry.getAllDefinitions());
            sendJsonResponse(exchange, 200, json);
        } else {
            sendResponse(exchange, 405, "Method Not Allowed");
        }
    }

    private void handleStatus(HttpExchange exchange) throws IOException {
        if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            String json = gson.toJson(latestMetrics);
            sendJsonResponse(exchange, 200, json);
        } else {
            sendResponse(exchange, 405, "Method Not Allowed");
        }
    }

    private void handleHistory(HttpExchange exchange) throws IOException {
        if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            String json = gson.toJson(history);
            sendJsonResponse(exchange, 200, json);
        } else {
            sendResponse(exchange, 405, "Method Not Allowed");
        }
    }

    private void handleRun(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }

        if (currentRunner != null && currentRunner.isRunning()) {
            sendJsonResponse(exchange, 400, "{\"error\": \"A scenario is currently executing. Click 'Stop' or wait a moment for it to complete.\"}");
            return;
        }

        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        ScenarioConfig config;
        try {
            config = gson.fromJson(body, ScenarioConfig.class);
            if (config == null) {
                config = ScenarioRegistry.getDefinition(ScenarioType.BOUNDED_BUFFER_CONTENTION).getDefaultConfig();
            }
        } catch (Exception e) {
            config = ScenarioRegistry.getDefinition(ScenarioType.BOUNDED_BUFFER_CONTENTION).getDefaultConfig();
        }

        final ScenarioConfig finalConfig = config;
        InvariantChecker checker = new InvariantChecker();

        currentRunner = new ScenarioRunner(finalConfig, checker, metrics -> {
            this.latestMetrics = metrics;
            broadcastSse(metrics);
        });

        runnerExecutor.submit(() -> {
            try {
                ScenarioResult result = currentRunner.execute();
                history.add(0, result);
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                latestMetrics.setStatus("COMPLETED");
                broadcastSse(latestMetrics);
            }
        });

        sendJsonResponse(exchange, 200, "{\"status\": \"STARTED\", \"scenario\": \"" + finalConfig.getScenarioType().getTitle() + "\"}");
    }

    private void handleStop(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }

        if (currentRunner != null) {
            currentRunner.stop();
            latestMetrics.setStatus("STOPPED");
            broadcastSse(latestMetrics);
            sendJsonResponse(exchange, 200, "{\"status\": \"STOPPING\"}");
        } else {
            sendJsonResponse(exchange, 200, "{\"status\": \"NO_RUNNER\"}");
        }
    }

    private void handleOsMapping(HttpExchange exchange) throws IOException {
        Map<String, Object> mapping = new LinkedHashMap<>();

        mapping.put("projectTitle", "Operating Systems Concurrency & Thread Safety PBL");
        mapping.put("targetLibrary", "Apache Commons Pool 2 (commons-pool2:2.13.1)");

        List<Map<String, String>> concepts = new ArrayList<>();

        concepts.add(Map.of(
                "osConcept", "Producer-Consumer & Bounded Buffers",
                "theory", "Producers add items to a buffer of capacity N; Consumers take items. If full, producers wait; if empty, consumers wait.",
                "commonsPoolClass", "LinkedBlockingDeque<T>",
                "implementation", "InterruptibleReentrantLock lock with Condition notEmpty and Condition notFull. borrowObject() calls notEmpty.await(); returnObject() calls notEmpty.signal().",
                "verifiedInvariant", "Bounded Capacity (Active + Idle <= MaxTotal) and Mutual Exclusion"
        ));

        concepts.add(Map.of(
                "osConcept", "Monitors & Condition Variables",
                "theory", "A synchronization construct allowing threads to have both mutual exclusion and the ability to wait for a specific condition to become true.",
                "commonsPoolClass", "GenericObjectPool<T>",
                "implementation", "makeObjectCountLock synchronized monitor handles capacity allocation. synchronized (p) protects individual pooled object state transitions.",
                "verifiedInvariant", "No multiple concurrent leases on the same object."
        ));

        concepts.add(Map.of(
                "osConcept", "Spurious Wakeups & Guarded Suspensions",
                "theory", "POSIX and Java threading specifications allow threads waiting on condition variables to awaken without a signal. Conditions MUST be checked in a loop.",
                "commonsPoolClass", "GenericObjectPool.borrowObject()",
                "implementation", "POOL-418/POOL-420 patch: While-loop explicitly recalculates remaining wait duration across spurious wakeups to guarantee timeouts.",
                "verifiedInvariant", "Accurate timeout bounds without hanging or early abort."
        ));

        concepts.add(Map.of(
                "osConcept", "Scheduling Fairness & Starvation",
                "theory", "Non-fair locks allow lock barging for higher throughput but risk thread starvation. Fair locks enforce strict FIFO order at the expense of context-switch overhead.",
                "commonsPoolClass", "LinkedBlockingDeque(fairness)",
                "implementation", "Configurable fair/non-fair ReentrantLock passed down through GenericObjectPoolConfig.setFairness(boolean).",
                "verifiedInvariant", "Wait-time variance comparison; FIFO scheduling vs non-fair throughput."
        ));

        concepts.add(Map.of(
                "osConcept", "Deadlock Freedom & Circular Wait",
                "theory", "Deadlock occurs when 4 Coffman conditions hold: Mutual Exclusion, Hold and Wait, No Preemption, Circular Wait.",
                "commonsPoolClass", "BaseGenericObjectPool / GenericObjectPool",
                "implementation", "Strict lock ordering hierarchy (evictionLock, makeObjectCountLock, pool deque lock). Proved cycle-free via ThreadMXBean.",
                "verifiedInvariant", "ThreadMXBean.findDeadlockedThreads() == 0 at all times."
        ));

        concepts.add(Map.of(
                "osConcept", "Race Conditions & Dual Invalidation (POOL-419)",
                "theory", "Data corruption occurring when unsynchronized threads interleave reads and writes to shared states.",
                "commonsPoolClass", "GenericObjectPool.invalidateObject() vs returnObject()",
                "implementation", "Atomic state check-and-set on PooledObjectState preventing double returns or corrupted idle/active counters.",
                "verifiedInvariant", "Safe handling of simultaneous return & invalidate without corrupted counts."
        ));

        mapping.put("mappings", concepts);
        sendJsonResponse(exchange, 200, gson.toJson(mapping));
    }

    private void handleSseStream(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.getResponseHeaders().set("Connection", "keep-alive");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, 0);

        OutputStream os = exchange.getResponseBody();
        sseClients.add(os);

        // Send initial state immediately
        String initialData = "data: " + gson.toJson(latestMetrics) + "\n\n";
        try {
            os.write(initialData.getBytes(StandardCharsets.UTF_8));
            os.flush();
        } catch (IOException e) {
            sseClients.remove(os);
            return;
        }

        // Keep connection open with periodic heartbeat so HttpServer does not close stream
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep(1500);
                os.write(": ping\n\n".getBytes(StandardCharsets.UTF_8));
                os.flush();
            } catch (Exception e) {
                sseClients.remove(os);
                break;
            }
        }
    }

    private void broadcastSse(SystemMetrics metrics) {
        String data = "data: " + gson.toJson(metrics) + "\n\n";
        byte[] bytes = data.getBytes(StandardCharsets.UTF_8);

        List<OutputStream> deadClients = new ArrayList<>();
        for (OutputStream os : sseClients) {
            try {
                os.write(bytes);
                os.flush();
            } catch (Exception e) {
                deadClients.add(os);
            }
        }
        sseClients.removeAll(deadClients);
    }

    private void sendJsonResponse(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendResponse(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path) || path.isEmpty()) {
                path = "/index.html";
            }

            // Try reading from classpath or filesystem
            InputStream is = getClass().getResourceAsStream("/web" + path);
            if (is == null) {
                Path filePath = Paths.get("src/main/resources/web", path);
                if (Files.exists(filePath)) {
                    is = Files.newInputStream(filePath);
                }
            }

            if (is == null) {
                String notFound = "<h1>404 Not Found</h1>";
                exchange.sendResponseHeaders(404, notFound.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(notFound.getBytes(StandardCharsets.UTF_8));
                }
                return;
            }

            byte[] bytes = is.readAllBytes();
            is.close();

            String contentType = "text/html; charset=UTF-8";
            if (path.endsWith(".css")) contentType = "text/css";
            else if (path.endsWith(".js")) contentType = "application/javascript";
            else if (path.endsWith(".json")) contentType = "application/json";

            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }
}
