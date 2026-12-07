package com.expensetracker;

import com.expensetracker.store.ExpenseStore;
import com.expensetracker.web.ApiHandler;
import com.expensetracker.web.StaticFileHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Application entry point for the Simple In-Memory Expense Tracker.
 * Starts Java's built-in HTTP server to serve both the frontend dashboard
 * and the REST API without any database or external framework.
 */
public class Main {
    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws IOException {
        int port = resolvePort(args);

        // Initialize the in-memory store (holds all expenses in RAM).
        ExpenseStore store = new ExpenseStore();

        // Locate the 'web' directory relative to the project working directory.
        Path webDirectory = Paths.get("web");

        // Create and configure the built-in JDK HTTP server.
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/expenses", new ApiHandler(store));
        server.createContext("/", new StaticFileHandler(webDirectory));

        // Use the default single-threaded executor (sufficient for a simple local dashboard).
        server.setExecutor(null);
        server.start();

        System.out.println("===========================================");
        System.out.println(" Simple Expense Tracker (In-Memory Java)   ");
        System.out.println(" Open in browser: http://localhost:" + port);
        System.out.println(" Press Ctrl+C to stop the server.          ");
        System.out.println("===========================================");
    }

    private static int resolvePort(String[] args) {
        if (args.length > 0) {
            try {
                return Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                System.err.println("Invalid port argument '" + args[0] + "', falling back to " + DEFAULT_PORT);
            }
        }
        return DEFAULT_PORT;
    }
}
