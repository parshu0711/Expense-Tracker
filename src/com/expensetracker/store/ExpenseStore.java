package com.expensetracker.store;

import com.expensetracker.model.Expense;
import com.expensetracker.util.JsonUtil;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory data store for expenses.
 * Replaces a traditional database by keeping all Expense objects inside a
 * synchronized Java Map in RAM while the server is running.
 */
public class ExpenseStore {
    // Preserves insertion order; all reads/writes synchronize on this map for thread safety.
    private final Map<Integer, Expense> expenses = new LinkedHashMap<>();

    // Generates unique sequential IDs safely across concurrent HTTP requests.
    private final AtomicInteger idGenerator = new AtomicInteger(1);

    /**
     * Initializes the in-memory store with a few sample expenses so the dashboard
     * is immediately useful on startup. Data resets whenever the Java app restarts.
     */
    public ExpenseStore() {
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();

        add("Morning Coffee & Bagel", 120.00, "Food", today);
        add("Metro Transit Pass", 60.00, "Transport", yesterday);
        add("Internet Bill", 799.00, "Bills", yesterday);
    }

    /**
     * Validates and adds a new expense to memory.
     *
     * @throws IllegalArgumentException if any field fails validation
     */
    public Expense add(String title, double amount, String category, String date) {
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty()) {
            throw new IllegalArgumentException("Title is required.");
        }
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Amount must be greater than 0.");
        }

        String cleanCategory = category == null ? "" : category.trim();
        if (cleanCategory.isEmpty()) {
            cleanCategory = "Other";
        }

        // Default to today's date if none provided; otherwise verify YYYY-MM-DD format.
        String cleanDate = (date == null || date.trim().isEmpty())
                ? LocalDate.now().toString()
                : date.trim();
        try {
            LocalDate.parse(cleanDate);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format.");
        }

        int id = idGenerator.getAndIncrement();
        Expense expense = new Expense(id, cleanTitle, amount, cleanCategory, cleanDate);

        synchronized (expenses) {
            expenses.put(id, expense);
        }
        return expense;
    }

    /**
     * Deletes an expense from memory by its ID.
     *
     * @return true if the expense existed and was removed; false otherwise
     */
    public boolean delete(int id) {
        synchronized (expenses) {
            return expenses.remove(id) != null;
        }
    }

    /**
     * Returns all expenses (optionally filtered by category), sorted newest first.
     */
    public List<Expense> list(String categoryFilter) {
        List<Expense> result = new ArrayList<>();
        boolean applyFilter = categoryFilter != null
                && !categoryFilter.trim().isEmpty()
                && !"All".equalsIgnoreCase(categoryFilter.trim());

        synchronized (expenses) {
            for (Expense expense : expenses.values()) {
                if (!applyFilter || expense.getCategory().equalsIgnoreCase(categoryFilter.trim())) {
                    result.add(expense);
                }
            }
        }

        // Sort by date descending, then by ID descending so newly added items appear at the top.
        result.sort(Comparator.comparing(Expense::getDate)
                .thenComparingInt(Expense::getId)
                .reversed());
        return result;
    }

    /**
     * Builds a combined JSON response containing the filtered list of expenses
     * and overall dashboard summary statistics computed from all in-memory records.
     */
    public String toDashboardJson(String categoryFilter) {
        List<Expense> filteredList = list(categoryFilter);

        double totalAmount = 0.0;
        int totalCount = 0;
        Map<String, Double> totalsByCategory = new LinkedHashMap<>();

        synchronized (expenses) {
            for (Expense expense : expenses.values()) {
                totalAmount += expense.getAmount();
                totalCount++;
                totalsByCategory.merge(expense.getCategory(), expense.getAmount(), Double::sum);
            }
        }

        // Determine which category has the highest total spending.
        String topCategory = "None";
        double maxCategorySpend = -1.0;
        for (Map.Entry<String, Double> entry : totalsByCategory.entrySet()) {
            if (entry.getValue() > maxCategorySpend) {
                maxCategorySpend = entry.getValue();
                topCategory = entry.getKey();
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("{");

        // 1. Serialize filtered expenses array
        sb.append("\"expenses\":[");
        for (int i = 0; i < filteredList.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(filteredList.get(i).toJson());
        }
        sb.append("],");

        // 2. Serialize overall summary metrics
        sb.append("\"summary\":{");
        sb.append("\"totalAmount\":").append(String.format(Locale.US, "%.2f", totalAmount)).append(",");
        sb.append("\"totalCount\":").append(totalCount).append(",");
        sb.append("\"topCategory\":\"").append(JsonUtil.escape(topCategory)).append("\",");

        // 3. Serialize category totals for the breakdown bars
        sb.append("\"byCategory\":{");
        int index = 0;
        for (Map.Entry<String, Double> entry : totalsByCategory.entrySet()) {
            if (index > 0) {
                sb.append(",");
            }
            sb.append("\"").append(JsonUtil.escape(entry.getKey())).append("\":")
              .append(String.format(Locale.US, "%.2f", entry.getValue()));
            index++;
        }
        sb.append("}");

        sb.append("}");
        sb.append("}");
        return sb.toString();
    }
}
