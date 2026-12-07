package com.expensetracker.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Serves static frontend files (HTML, JS, CSS) from the local 'web' folder.
 */
public class StaticFileHandler implements HttpHandler {
    private final Path webRoot;

    public StaticFileHandler(Path webRoot) {
        this.webRoot = webRoot.toAbsolutePath().normalize();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        String requestPath = exchange.getRequestURI().getPath();
        // Serve index.html for the root URL.
        String relativePath = "/".equals(requestPath) ? "index.html" : requestPath.substring(1);

        // Normalize and verify the resolved path stays inside webRoot (prevents directory traversal).
        Path targetFile = webRoot.resolve(relativePath).normalize();
        if (!targetFile.startsWith(webRoot) || !Files.isRegularFile(targetFile)) {
            sendText(exchange, 404, "File Not Found");
            return;
        }

        byte[] content = Files.readAllBytes(targetFile);
        exchange.getResponseHeaders().set("Content-Type", detectContentType(targetFile.getFileName().toString()));
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(content);
        }
    }

    private String detectContentType(String filename) {
        if (filename.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (filename.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (filename.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        return "application/octet-stream";
    }

    private void sendText(HttpExchange exchange, int statusCode, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
