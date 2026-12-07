# Simple Expense Tracker (Java + HTML/Tailwind/JS)

A lightweight personal expense tracker with a dependency-free Java backend using **in-memory storage** (no database) and a clean HTML + Tailwind CSS + JavaScript dashboard.

## Project Structure

- `src/com/expensetracker/Main.java` — Starts Java's built-in `HttpServer` on port `8080`.
- `src/com/expensetracker/model/Expense.java` — Expense data model and JSON serializer.
- `src/com/expensetracker/store/ExpenseStore.java` — Thread-safe in-memory store (`LinkedHashMap` + `AtomicInteger`) and summary calculator.
- `src/com/expensetracker/web/ApiHandler.java` — REST endpoints (`GET`, `POST`, `DELETE` on `/api/expenses`).
- `src/com/expensetracker/web/StaticFileHandler.java` — Serves static files from `web/`.
- `src/com/expensetracker/util/JsonUtil.java` — Zero-dependency JSON escaping and flat-object parsing.
- `web/index.html` & `web/app.js` — Simple dashboard UI using Tailwind CSS and vanilla JS.

## How to Compile & Run (Windows PowerShell)

Requires JDK 11 or newer.

```powershell
mkdir out -Force
javac -d out (Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
java -cp out com.expensetracker.Main
```

Then open **http://localhost:8080** in your browser.
