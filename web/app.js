// Frontend controller for the Simple Expense Tracker dashboard.
// Communicates with the Java HttpServer REST API at /api/expenses.

const API_URL = "/api/expenses";

// DOM element references
const expenseForm = document.getElementById("expense-form");
const formMessage = document.getElementById("form-message");
const dateInput = document.getElementById("date");
const categoryFilter = document.getElementById("category-filter");

const totalAmountEl = document.getElementById("total-amount");
const totalCountEl = document.getElementById("total-count");
const topCategoryEl = document.getElementById("top-category");
const breakdownEl = document.getElementById("category-breakdown");
const expenseListEl = document.getElementById("expense-list");

// Initialize the date picker with today's local date (YYYY-MM-DD).
function setDefaultDate() {
  const today = new Date();
  const yyyy = today.getFullYear();
  const mm = String(today.getMonth() + 1).padStart(2, "0");
  const dd = String(today.getDate()).padStart(2, "0");
  dateInput.value = `${yyyy}-${mm}-${dd}`;
}

// Formats a numeric value as Indian Rupees (e.g., ₹1,250.50).
function formatCurrency(value) {
  const formatted = Number(value || 0).toLocaleString("en-IN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
  return `₹${formatted}`;
}

// Escapes HTML special characters to safely render user-entered text.
function escapeHtml(text) {
  const div = document.createElement("div");
  div.textContent = text;
  return div.innerHTML;
}

// Shows a temporary success or error banner above the Add Expense form.
function showMessage(text, isError = false) {
  formMessage.textContent = text;
  formMessage.className = isError
    ? "mb-4 px-3 py-2 rounded-lg text-sm bg-rose-50 text-rose-700 border border-rose-200"
    : "mb-4 px-3 py-2 rounded-lg text-sm bg-emerald-50 text-emerald-700 border border-emerald-200";
  formMessage.classList.remove("hidden");
}

// Fetches expenses + summary stats from the Java backend and updates the UI.
async function loadDashboard() {
  const selectedCategory = categoryFilter.value;
  const query = selectedCategory !== "All"
    ? `?category=${encodeURIComponent(selectedCategory)}`
    : "";

  try {
    const response = await fetch(`${API_URL}${query}`);
    if (!response.ok) {
      throw new Error("Failed to load expenses.");
    }
    const data = await response.json();
    renderSummary(data.summary);
    renderBreakdown(data.summary);
    renderExpenses(data.expenses);
  } catch (err) {
    expenseListEl.innerHTML = `
      <tr>
        <td colspan="5" class="py-6 text-center text-rose-600">
          Unable to connect to the Java backend.
        </td>
      </tr>`;
  }
}

// Updates the 3 top summary cards.
function renderSummary(summary) {
  totalAmountEl.textContent = formatCurrency(summary.totalAmount);
  totalCountEl.textContent = String(summary.totalCount);
  topCategoryEl.textContent = summary.topCategory || "None";
}

// Renders simple horizontal progress bars for spending per category.
function renderBreakdown(summary) {
  const entries = Object.entries(summary.byCategory || {});
  if (entries.length === 0) {
    breakdownEl.innerHTML = `<p class="text-slate-400">No expenses recorded yet.</p>`;
    return;
  }

  const total = summary.totalAmount > 0 ? summary.totalAmount : 1;
  // Sort categories from highest spend to lowest spend.
  entries.sort((a, b) => b[1] - a[1]);

  breakdownEl.innerHTML = entries
    .map(([category, amount]) => {
      const percent = Math.round((amount / total) * 100);
      return `
        <div>
          <div class="flex justify-between text-xs font-medium mb-1">
            <span class="text-slate-700">${escapeHtml(category)}</span>
            <span class="text-slate-500">${formatCurrency(amount)} (${percent}%)</span>
          </div>
          <div class="w-full bg-slate-100 rounded-full h-2">
            <div class="bg-indigo-600 h-2 rounded-full" style="width: ${percent}%"></div>
          </div>
        </div>
      `;
    })
    .join("");
}

// Renders each expense row in the table with a Delete action button.
function renderExpenses(expenses) {
  if (!expenses || expenses.length === 0) {
    expenseListEl.innerHTML = `
      <tr>
        <td colspan="5" class="py-6 text-center text-slate-400">
          No expenses found for this view.
        </td>
      </tr>`;
    return;
  }

  expenseListEl.innerHTML = expenses
    .map((item) => `
      <tr class="hover:bg-slate-50">
        <td class="py-3 pr-3 text-slate-500 whitespace-nowrap">${escapeHtml(item.date)}</td>
        <td class="py-3 pr-3 font-medium text-slate-800">${escapeHtml(item.title)}</td>
        <td class="py-3 pr-3">
          <span class="inline-block px-2 py-0.5 rounded-md text-xs font-medium bg-slate-100 text-slate-700">
            ${escapeHtml(item.category)}
          </span>
        </td>
        <td class="py-3 pr-3 text-right font-semibold text-slate-900 whitespace-nowrap">
          ${formatCurrency(item.amount)}
        </td>
        <td class="py-3 text-right">
          <button
            type="button"
            onclick="deleteExpense(${item.id})"
            class="text-xs font-medium text-rose-600 hover:text-rose-800"
          >
            Delete
          </button>
        </td>
      </tr>
    `)
    .join("");
}

// Sends a POST request to add a new expense into Java's in-memory store.
expenseForm.addEventListener("submit", async (event) => {
  event.preventDefault();

  const payload = {
    title: document.getElementById("title").value,
    amount: parseFloat(document.getElementById("amount").value),
    category: document.getElementById("category").value,
    date: dateInput.value
  };

  try {
    const response = await fetch(API_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });

    const result = await response.json();
    if (!response.ok) {
      showMessage(result.error || "Could not save expense.", true);
      return;
    }

    expenseForm.reset();
    setDefaultDate();
    showMessage("Expense added to memory.");
    await loadDashboard();
  } catch (err) {
    showMessage("Network error while saving expense.", true);
  }
});

// Sends a DELETE request to remove an expense by ID from memory.
async function deleteExpense(id) {
  try {
    const response = await fetch(`${API_URL}/${id}`, { method: "DELETE" });
    if (response.ok) {
      await loadDashboard();
    }
  } catch (err) {
    showMessage("Failed to delete expense.", true);
  }
}

// Reload list whenever the user changes the category filter.
categoryFilter.addEventListener("change", loadDashboard);

// Initial page boot
setDefaultDate();
loadDashboard();
