package com.expensetracker.web;

import com.expensetracker.model.Expense;
import com.expensetracker.store.ExpenseStore;
import com.expensetracker.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Handles REST API requests under /api/expenses.
 * Supported endpoints:
 * - GET    /api/expenses              (returns expenses + summary; supports ?category=...)
 * - POST   /api/expenses              (creates a new expense from JSON body)
 * - DELETE /api/expenses/{id}         (deletes an expense by ID)
 */
public class ApiHandler implements HttpHandler {
    private static final String BASE_PATH = "/api/expenses";
    private final ExpenseStore store;

    public ApiHandler(ExpenseStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        try {
            if ("GET".equalsIgnoreCase(method) && BASE_PATH.equals(path)) {
                handleGet(exchange);
            } else if ("POST".equalsIgnoreCase(method) && BASE_PATH.equals(path)) {
                handlePost(exchange);
            } else if ("DELETE".equalsIgnoreCase(method) && path.startsWith(BASE_PATH + "/")) {
                handleDelete(exchange, path);
            } else {
                sendJson(exchange, 405, "{\"error\":\"Method or endpoint not allowed.\"}");
            }
        } catch (IllegalArgumentException ex) {
            // Return 400 Bad Request for invalid user input or malformed JSON.
            sendJson(exchange, 400, "{\"error\":\"" + JsonUtil.escape(ex.getMessage()) + "\"}");
        } catch (Exception ex) {
            sendJson(exchange, 500, "{\"error\":\"Internal server error.\"}");
        }
    }

    private void handleGet(HttpExchange exchange) throws IOException {
        String category = extractQueryParam(exchange.getRequestURI().getRawQuery(), "category");
        String payload = store.toDashboardJson(category);
        sendJson(exchange, 200, payload);
    }

    private void handlePost(HttpExchange exchange) throws IOException {
        String body = readRequestBody(exchange.getRequestBody());
        Map<String, String> fields = JsonUtil.parseFlatObject(body);

        String title = fields.get("title");
        String category = fields.get("category");
        String date = fields.get("date");

        double amount;
        try {
            amount = Double.parseDouble(fields.getOrDefault("amount", "0"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Amount must be a valid number.");
        }

        Expense created = store.add(title, amount, category, date);
        sendJson(exchange, 201, created.toJson());
    }

    private void handleDelete(HttpExchange exchange, String path) throws IOException {
        String idSegment = path.substring((BASE_PATH + "/").length());
        int id;
        try {
            id = Integer.parseInt(idSegment);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Expense ID must be an integer.");
        }

        boolean removed = store.delete(id);
        if (!removed) {
            sendJson(exchange, 404, "{\"error\":\"Expense not found.\"}");
            return;
        }
        sendJson(exchange, 200, "{\"deleted\":true,\"id\":" + id + "}");
    }

    /**
     * Extracts a single URL-decoded query parameter from the raw query string.
     */
    private String extractQueryParam(String rawQuery, String key) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            int eqIndex = pair.indexOf('=');
            if (eqIndex > 0) {
                String paramKey = URLDecoder.decode(pair.substring(0, eqIndex), StandardCharsets.UTF_8);
                if (key.equals(paramKey)) {
                    return URLDecoder.decode(pair.substring(eqIndex + 1), StandardCharsets.UTF_8);
                }
            }
        }
        return null;
    }

    private String readRequestBody(InputStream input) throws IOException {
        byte[] bytes = input.readAllBytes();
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
