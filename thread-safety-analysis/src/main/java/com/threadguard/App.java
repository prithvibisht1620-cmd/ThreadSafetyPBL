package com.threadguard;

import com.threadguard.web.SimpleWebServer;

/**
 * ThreadGuard: Operating Systems Thread Safety & Resource Pool Analysis Harness.
 * Main entry point launching the interactive Web UI and REST API.
 */
public class App {
    public static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {}
        }

        try {
            SimpleWebServer server = new SimpleWebServer(port);
            server.start();

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("Shutting down ThreadGuard server...");
                server.stop();
            }));

            // Keep main thread alive
            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println("Failed to start server: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
