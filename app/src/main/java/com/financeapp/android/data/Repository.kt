package com.financeapp.android.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

class FinanceRepository(context: Context) {

    private val helper = FinanceDb(context.applicationContext)
    private val mutex = Mutex()

    private val _data = MutableStateFlow(FinanceData())
    val data: StateFlow<FinanceData> = _data.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    suspend fun initialize() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val db = helper.writableDatabase
                    if (count(db, "categories") == 0L) FinanceDb.insertDefaultCategories(db)
                    if (count(db, "income_categories") == 0L) FinanceDb.insertDefaultCategories(db)
                    processRecurringLocked(db, LocalDate.now())
                    _data.value = loadAll(db)
                } catch (error: Throwable) {
                    Log.e(TAG, "Failed to initialise finance database", error)
                } finally {
                    _ready.value = true
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Reading
    // ------------------------------------------------------------------

    private fun loadAll(db: SQLiteDatabase = helper.readableDatabase): FinanceData = FinanceData(
        categories = loadCategories(db, "categories"),
        incomeCategories = loadCategories(db, "income_categories"),
        entries = loadEntries(db),
        budgets = loadBudgets(db),
        debts = loadDebts(db),
        debtPayments = loadDebtPayments(db),
        recurring = loadRecurring(db),
    )

    private fun loadCategories(db: SQLiteDatabase, table: String): List<Category> {
        val list = ArrayList<Category>()
        db.rawQuery(
            "SELECT id, name, color_index FROM $table ORDER BY name COLLATE NOCASE",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += Category(cursor.getLong(0), cursor.getString(1), cursor.getInt(2))
            }
        }
        return list
    }

    private fun loadEntries(db: SQLiteDatabase): List<Entry> {
        val list = ArrayList<Entry>()
        db.rawQuery(
            "SELECT id, type, category_id, amount_cents, description, date_epoch_day, status, receipt_path, created_at " +
                "FROM entries ORDER BY date_epoch_day DESC, id DESC",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += Entry(
                    id = cursor.getLong(0),
                    type = cursor.getString(1),
                    categoryId = cursor.getLong(2),
                    amountCents = cursor.getLong(3),
                    description = cursor.getString(4) ?: "",
                    dateEpochDay = cursor.getLong(5),
                    status = cursor.getString(6),
                    receiptPath = if (cursor.isNull(7)) null else cursor.getString(7),
                    createdAt = cursor.getLong(8),
                )
            }
        }
        return list
    }

    private fun loadBudgets(db: SQLiteDatabase): List<Budget> {
        val list = ArrayList<Budget>()
        db.rawQuery(
            "SELECT id, category_id, month_key, amount_cents FROM budgets ORDER BY month_key DESC, id",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += Budget(cursor.getLong(0), cursor.getLong(1), cursor.getString(2), cursor.getLong(3))
            }
        }
        return list
    }

    private fun loadDebts(db: SQLiteDatabase): List<Debt> {
        val list = ArrayList<Debt>()
        db.rawQuery(
            "SELECT id, creditor, amount_cents, remaining_cents, due_epoch_day, description, status, created_at " +
                "FROM debts ORDER BY CASE WHEN status = 'paid' THEN 1 ELSE 0 END, due_epoch_day IS NULL, due_epoch_day, creditor",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += Debt(
                    id = cursor.getLong(0),
                    creditor = cursor.getString(1),
                    amountCents = cursor.getLong(2),
                    remainingCents = cursor.getLong(3),
                    dueEpochDay = if (cursor.isNull(4)) null else cursor.getLong(4),
                    description = cursor.getString(5) ?: "",
                    status = cursor.getString(6),
                    createdAt = cursor.getLong(7),
                )
            }
        }
        return list
    }

    private fun loadDebtPayments(db: SQLiteDatabase): List<DebtPayment> {
        val list = ArrayList<DebtPayment>()
        db.rawQuery(
            "SELECT id, debt_id, amount_cents, date_epoch_day, note FROM debt_payments " +
                "ORDER BY date_epoch_day DESC, id DESC",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += DebtPayment(
                    cursor.getLong(0),
                    cursor.getLong(1),
                    cursor.getLong(2),
                    cursor.getLong(3),
                    cursor.getString(4) ?: "",
                )
            }
        }
        return list
    }

    private fun loadRecurring(db: SQLiteDatabase): List<RecurringEntry> {
        val list = ArrayList<RecurringEntry>()
        db.rawQuery(
            "SELECT id, type, category_id, amount_cents, description, frequency, start_epoch_day, next_epoch_day, " +
                "status, active, created_at FROM recurring ORDER BY active DESC, next_epoch_day",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += RecurringEntry(
                    id = cursor.getLong(0),
                    type = cursor.getString(1),
                    categoryId = cursor.getLong(2),
                    amountCents = cursor.getLong(3),
                    description = cursor.getString(4) ?: "",
                    frequency = cursor.getString(5),
                    startEpochDay = cursor.getLong(6),
                    nextEpochDay = cursor.getLong(7),
                    status = cursor.getString(8),
                    active = cursor.getInt(9) == 1,
                    createdAt = cursor.getLong(10),
                )
            }
        }
        return list
    }

    // ------------------------------------------------------------------
    // Writing
    // ------------------------------------------------------------------

    private suspend fun <T> write(block: (SQLiteDatabase) -> T): Result<T> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val db = helper.writableDatabase
                try {
                    db.beginTransaction()
                    try {
                        val result = block(db)
                        db.setTransactionSuccessful()
                        _data.value = loadAll(db)
                        Result.success(result)
                    } finally {
                        db.endTransaction()
                    }
                } catch (error: Throwable) {
                    Result.failure(error)
                }
            }
        }

    suspend fun addCategory(name: String, income: Boolean): Result<Unit> = write { db ->
        val table = if (income) "income_categories" else "categories"
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Enter a category name." }
        val colorIndex = (count(db, table) % CATEGORY_COLOR_COUNT).toInt()
        val values = ContentValues().apply {
            put("name", trimmed)
            put("color_index", colorIndex)
        }
        db.insertOrThrow(table, null, values)
    }

    suspend fun renameCategory(id: Long, name: String, income: Boolean): Result<Unit> = write { db ->
        val table = if (income) "income_categories" else "categories"
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Enter a category name." }
        val values = ContentValues().apply { put("name", trimmed) }
        val rows = db.update(table, values, "id = ?", arrayOf(id.toString()))
        if (rows == 0) error("Category not found.")
    }

    suspend fun deleteCategory(id: Long, income: Boolean): Result<Unit> = write { db ->
        val table = if (income) "income_categories" else "categories"
        val type = if (income) TYPE_INCOME else TYPE_EXPENSE
        val used = countEntriesForCategory(db, id, type)
        if (used > 0) {
            throw IllegalStateException(
                "This category is used by $used transaction${if (used == 1L) "" else "s"}. " +
                    "Move or delete those first.",
            )
        }
        val recurring = countRecurringForCategory(db, id, type)
        if (recurring > 0) {
            throw IllegalStateException(
                "This category is used by a recurring entry. Delete the schedule first.",
            )
        }
        if (!income) {
            db.delete("budgets", "category_id = ?", arrayOf(id.toString()))
        }
        db.delete(table, "id = ?", arrayOf(id.toString()))
    }

    suspend fun saveEntry(entry: Entry): Result<Unit> = write { db ->
        require(entry.amountCents > 0L) { "Enter an amount greater than zero." }
        if (entry.id == 0L) {
            insertEntry(db, entry)
        } else {
            val rows = db.update("entries", entryValues(entry), "id = ?", arrayOf(entry.id.toString()))
            if (rows == 0) error("Transaction not found.")
        }
    }

    suspend fun deleteEntry(id: Long): Result<Unit> = write { db ->
        db.delete("entries", "id = ?", arrayOf(id.toString()))
    }

    suspend fun setBudget(categoryId: Long, month: YearMonth, amountCents: Long): Result<Unit> = write { db ->
        val key = monthKey(month)
        if (amountCents <= 0L) {
            db.delete("budgets", "category_id = ? AND month_key = ?", arrayOf(categoryId.toString(), key))
        } else {
            val values = ContentValues().apply {
                put("category_id", categoryId)
                put("month_key", key)
                put("amount_cents", amountCents)
            }
            db.insertWithOnConflict("budgets", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    suspend fun copyBudgets(from: YearMonth, to: YearMonth): Result<Int> = write { db ->
        val rows = ArrayList<Pair<Long, Long>>()
        db.rawQuery(
            "SELECT category_id, amount_cents FROM budgets WHERE month_key = ?",
            arrayOf(monthKey(from)),
        ).use { cursor ->
            while (cursor.moveToNext()) rows += cursor.getLong(0) to cursor.getLong(1)
        }
        for ((categoryId, amount) in rows) {
            val values = ContentValues().apply {
                put("category_id", categoryId)
                put("month_key", monthKey(to))
                put("amount_cents", amount)
            }
            db.insertWithOnConflict("budgets", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
        rows.size
    }

    suspend fun addDebt(debt: Debt): Result<Unit> = write { db ->
        require(debt.creditor.trim().isNotEmpty()) { "Enter who you owe." }
        require(debt.amountCents > 0L) { "Enter an amount greater than zero." }
        val remaining = debt.remainingCents.coerceIn(0L, debt.amountCents)
        val values = debtValues(debt.copy(remainingCents = remaining, status = debtStatus(remaining, debt.amountCents)))
        values.remove("id")
        db.insertOrThrow("debts", null, values)
    }

    suspend fun updateDebt(debt: Debt): Result<Unit> = write { db ->
        require(debt.creditor.trim().isNotEmpty()) { "Enter who you owe." }
        require(debt.amountCents > 0L) { "Enter an amount greater than zero." }
        val remaining = debt.remainingCents.coerceIn(0L, debt.amountCents)
        val values = debtValues(debt.copy(remainingCents = remaining, status = debtStatus(remaining, debt.amountCents)))
        val rows = db.update("debts", values, "id = ?", arrayOf(debt.id.toString()))
        if (rows == 0) error("Debt not found.")
    }

    suspend fun deleteDebt(id: Long): Result<Unit> = write { db ->
        db.delete("debt_payments", "debt_id = ?", arrayOf(id.toString()))
        db.delete("debts", "id = ?", arrayOf(id.toString()))
    }

    suspend fun recordDebtPayment(
        debtId: Long,
        amountCents: Long,
        date: LocalDate,
        note: String,
    ): Result<Long> = write { db ->
        require(amountCents > 0L) { "Enter a payment greater than zero." }
        var remaining = 0L
        var original = 0L
        db.rawQuery(
            "SELECT amount_cents, remaining_cents FROM debts WHERE id = ?",
            arrayOf(debtId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) error("Debt not found.")
            original = cursor.getLong(0)
            remaining = cursor.getLong(1)
        }
        val applied = amountCents.coerceAtMost(remaining)
        require(applied > 0L) { "This debt is already fully paid." }
        val payment = ContentValues().apply {
            put("debt_id", debtId)
            put("amount_cents", applied)
            put("date_epoch_day", date.toEpochDay())
            put("note", note.trim())
        }
        db.insertOrThrow("debt_payments", null, payment)
        val newRemaining = (remaining - applied).coerceAtLeast(0L)
        val values = ContentValues().apply {
            put("remaining_cents", newRemaining)
            put("status", debtStatus(newRemaining, original))
        }
        db.update("debts", values, "id = ?", arrayOf(debtId.toString()))
        applied
    }

    suspend fun addRecurring(entry: RecurringEntry): Result<Unit> = write { db ->
        require(entry.amountCents > 0L) { "Enter an amount greater than zero." }
        val values = recurringValues(entry)
        values.remove("id")
        db.insertOrThrow("recurring", null, values)
    }

    suspend fun updateRecurring(entry: RecurringEntry): Result<Unit> = write { db ->
        val rows = db.update("recurring", recurringValues(entry), "id = ?", arrayOf(entry.id.toString()))
        if (rows == 0) error("Recurring entry not found.")
    }

    suspend fun toggleRecurring(id: Long, active: Boolean): Result<Unit> = write { db ->
        val values = ContentValues().apply { put("active", if (active) 1 else 0) }
        db.update("recurring", values, "id = ?", arrayOf(id.toString()))
    }

    suspend fun deleteRecurring(id: Long): Result<Unit> = write { db ->
        db.delete("recurring", "id = ?", arrayOf(id.toString()))
    }

    suspend fun processRecurring(): Result<Int> = write { db ->
        processRecurringLocked(db, LocalDate.now())
    }

    private fun processRecurringLocked(db: SQLiteDatabase, today: LocalDate): Int {
        val due = ArrayList<RecurringEntry>()
        db.rawQuery(
            "SELECT id, type, category_id, amount_cents, description, frequency, start_epoch_day, next_epoch_day, " +
                "status, active, created_at FROM recurring WHERE active = 1 AND next_epoch_day <= ?",
            arrayOf(today.toEpochDay().toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                due += RecurringEntry(
                    id = cursor.getLong(0),
                    type = cursor.getString(1),
                    categoryId = cursor.getLong(2),
                    amountCents = cursor.getLong(3),
                    description = cursor.getString(4) ?: "",
                    frequency = cursor.getString(5),
                    startEpochDay = cursor.getLong(6),
                    nextEpochDay = cursor.getLong(7),
                    status = cursor.getString(8),
                    active = cursor.getInt(9) == 1,
                    createdAt = cursor.getLong(10),
                )
            }
        }
        var created = 0
        for (entry in due) {
            if (!categoryExists(db, entry.type, entry.categoryId)) {
                val values = ContentValues().apply { put("active", 0) }
                db.update("recurring", values, "id = ?", arrayOf(entry.id.toString()))
                continue
            }
            var next = LocalDate.ofEpochDay(entry.nextEpochDay)
            var guard = 0
            while (!next.isAfter(today) && guard < 120) {
                insertEntry(
                    db,
                    Entry(
                        type = entry.type,
                        categoryId = entry.categoryId,
                        amountCents = entry.amountCents,
                        description = entry.description.ifBlank { "Recurring entry" },
                        dateEpochDay = next.toEpochDay(),
                        status = entry.status,
                    ),
                )
                created++
                next = nextRecurringDate(next, entry.frequency)
                guard++
            }
            val values = ContentValues().apply { put("next_epoch_day", next.toEpochDay()) }
            db.update("recurring", values, "id = ?", arrayOf(entry.id.toString()))
        }
        return created
    }

    // ------------------------------------------------------------------
    // Demo data / reset
    // ------------------------------------------------------------------

    suspend fun loadDemoData(): Result<Unit> = write { db ->
        if (count(db, "entries") > 0L) {
            throw IllegalStateException("Demo data can only be added when the ledger is empty.")
        }
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        fun category(table: String, name: String): Long {
            db.rawQuery("SELECT id FROM $table WHERE name = ? LIMIT 1", arrayOf(name)).use { cursor ->
                if (cursor.moveToFirst()) return cursor.getLong(0)
            }
            error("Default category $name is missing.")
        }
        fun tzs(amount: Long): Long = amount * 100

        val salary = category("income_categories", "Salary")
        val freelance = category("income_categories", "Freelance")
        val food = category("categories", "Food & Dining")
        val transport = category("categories", "Transportation")
        val rent = category("categories", "Rent/Mortgage")
        val utilities = category("categories", "Utilities")
        val shopping = category("categories", "Shopping")
        val entertainment = category("categories", "Entertainment")
        val health = category("categories", "Health")

        for (offset in 2 downTo 0) {
            val target = month.minusMonths(offset.toLong())
            val day = { d: Int -> target.atDay(d.coerceAtMost(target.lengthOfMonth())).toEpochDay() }
            insertEntry(db, Entry(type = TYPE_INCOME, categoryId = salary, amountCents = tzs(1_800_000), description = "Monthly salary", dateEpochDay = day(1), status = STATUS_RECEIVED))
            if (offset == 0) {
                insertEntry(db, Entry(type = TYPE_INCOME, categoryId = freelance, amountCents = tzs(350_000), description = "Website project", dateEpochDay = day(12), status = STATUS_EXPECTED))
            }
            insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = rent, amountCents = tzs(450_000), description = "Apartment rent", dateEpochDay = day(3), status = STATUS_COMPLETED))
            insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = food, amountCents = tzs(85_000), description = "Groceries", dateEpochDay = day(5), status = STATUS_COMPLETED))
            insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = food, amountCents = tzs(62_500), description = "Groceries", dateEpochDay = day(19), status = STATUS_COMPLETED))
            insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = transport, amountCents = tzs(45_000), description = "Fuel", dateEpochDay = day(8), status = STATUS_COMPLETED))
            insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = utilities, amountCents = tzs(120_000), description = "Electricity", dateEpochDay = day(10), status = STATUS_COMPLETED))
            insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = shopping, amountCents = tzs(75_000), description = "Household items", dateEpochDay = day(15), status = STATUS_COMPLETED))
            if (offset == 0) {
                insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = entertainment, amountCents = tzs(40_000), description = "Movie night", dateEpochDay = today.toEpochDay(), status = STATUS_COMPLETED))
                insertEntry(db, Entry(type = TYPE_EXPENSE, categoryId = health, amountCents = tzs(60_000), description = "Pharmacy", dateEpochDay = today.toEpochDay(), status = STATUS_PLANNED))
            }
        }

        val budgetValues = listOf(
            food to tzs(300_000),
            transport to tzs(150_000),
            shopping to tzs(200_000),
            utilities to tzs(150_000),
            entertainment to tzs(100_000),
            rent to tzs(500_000),
        )
        for ((categoryId, amount) in budgetValues) {
            val values = ContentValues().apply {
                put("category_id", categoryId)
                put("month_key", monthKey(month))
                put("amount_cents", amount)
            }
            db.insertWithOnConflict("budgets", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }

        val debtValues = ContentValues().apply {
            put("creditor", "CRDB Bank")
            put("amount_cents", tzs(1_200_000))
            put("remaining_cents", tzs(700_000))
            put("due_epoch_day", today.plusDays(21).toEpochDay())
            put("description", "Personal loan")
            put("status", "partially_paid")
            put("created_at", System.currentTimeMillis())
        }
        val debtId = db.insertOrThrow("debts", null, debtValues)
        val payment = ContentValues().apply {
            put("debt_id", debtId)
            put("amount_cents", tzs(500_000))
            put("date_epoch_day", today.minusDays(10).toEpochDay())
            put("note", "First instalment")
        }
        db.insertOrThrow("debt_payments", null, payment)
    }

    suspend fun resetAll(): Result<Unit> = write { db ->
        db.delete("debt_payments", null, null)
        db.delete("budgets", null, null)
        db.delete("entries", null, null)
        db.delete("debts", null, null)
        db.delete("recurring", null, null)
        db.delete("categories", null, null)
        db.delete("income_categories", null, null)
        db.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('entries','budgets','debts','debt_payments','recurring','categories','income_categories')")
        FinanceDb.insertDefaultCategories(db)
    }

    // ------------------------------------------------------------------
    // Backup / restore
    // ------------------------------------------------------------------

    suspend fun exportJson(settings: AppSettings): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val data = loadAll()
                val root = JSONObject()
                root.put("app", "FinanceApp Android")
                root.put("format", 1)
                root.put("exportedAt", System.currentTimeMillis())
                root.put("settings", settings.toJson())
                root.put("categories", categoriesToJson(data.categories))
                root.put("incomeCategories", categoriesToJson(data.incomeCategories))
                root.put("entries", entriesToJson(data.entries))
                root.put("budgets", budgetsToJson(data.budgets))
                root.put("debts", debtsToJson(data.debts))
                root.put("debtPayments", paymentsToJson(data.debtPayments))
                root.put("recurring", recurringToJson(data.recurring))
                root.toString(2)
            }
        }
    }

    suspend fun importJson(text: String): Result<AppSettings?> = write { db ->
        val root = JSONObject(text)
        val categories = root.optJSONArray("categories")?.toCategories().orEmpty()
        val incomeCategories = root.optJSONArray("incomeCategories")?.toCategories().orEmpty()
        val entries = root.optJSONArray("entries")?.toEntries().orEmpty()
        val budgets = root.optJSONArray("budgets")?.toBudgets().orEmpty()
        val debts = root.optJSONArray("debts")?.toDebts().orEmpty()
        val payments = root.optJSONArray("debtPayments")?.toPayments().orEmpty()
        val recurring = root.optJSONArray("recurring")?.toRecurring().orEmpty()

        db.delete("debt_payments", null, null)
        db.delete("budgets", null, null)
        db.delete("entries", null, null)
        db.delete("debts", null, null)
        db.delete("recurring", null, null)
        db.delete("categories", null, null)
        db.delete("income_categories", null, null)

        categories.forEach { db.insertWithOnConflict("categories", null, categoryValues(it), SQLiteDatabase.CONFLICT_REPLACE) }
        incomeCategories.forEach { db.insertWithOnConflict("income_categories", null, categoryValues(it), SQLiteDatabase.CONFLICT_REPLACE) }
        if (categories.isEmpty()) FinanceDb.insertDefaultCategories(db)
        entries.forEach { insertEntry(db, it, keepId = true) }
        budgets.forEach { db.insertWithOnConflict("budgets", null, budgetValues(it), SQLiteDatabase.CONFLICT_REPLACE) }
        debts.forEach { db.insertWithOnConflict("debts", null, debtValues(it), SQLiteDatabase.CONFLICT_REPLACE) }
        payments.forEach { db.insertWithOnConflict("debt_payments", null, paymentValues(it), SQLiteDatabase.CONFLICT_REPLACE) }
        recurring.forEach { db.insertWithOnConflict("recurring", null, recurringValues(it), SQLiteDatabase.CONFLICT_REPLACE) }

        root.optJSONObject("settings")?.toSettings()
    }

    // ------------------------------------------------------------------
    // ContentValues / JSON helpers
    // ------------------------------------------------------------------

    private fun insertEntry(db: SQLiteDatabase, entry: Entry, keepId: Boolean = false) {
        val values = entryValues(entry)
        if (!keepId) values.remove("id")
        db.insertOrThrow("entries", null, values)
    }

    private fun entryValues(entry: Entry): ContentValues = ContentValues().apply {
        if (entry.id > 0L) put("id", entry.id)
        put("type", entry.type)
        put("category_id", entry.categoryId)
        put("amount_cents", entry.amountCents)
        put("description", entry.description.trim())
        put("date_epoch_day", entry.dateEpochDay)
        put("status", entry.status)
        if (entry.receiptPath.isNullOrBlank()) putNull("receipt_path") else put("receipt_path", entry.receiptPath)
        put("created_at", entry.createdAt)
    }

    private fun categoryValues(category: Category): ContentValues = ContentValues().apply {
        if (category.id > 0L) put("id", category.id)
        put("name", category.name)
        put("color_index", category.colorIndex)
    }

    private fun budgetValues(budget: Budget): ContentValues = ContentValues().apply {
        if (budget.id > 0L) put("id", budget.id)
        put("category_id", budget.categoryId)
        put("month_key", budget.monthKey)
        put("amount_cents", budget.amountCents)
    }

    private fun debtValues(debt: Debt): ContentValues = ContentValues().apply {
        if (debt.id > 0L) put("id", debt.id)
        put("creditor", debt.creditor.trim())
        put("amount_cents", debt.amountCents)
        put("remaining_cents", debt.remainingCents)
        if (debt.dueEpochDay == null) putNull("due_epoch_day") else put("due_epoch_day", debt.dueEpochDay)
        put("description", debt.description.trim())
        put("status", debt.status)
        put("created_at", debt.createdAt)
    }

    private fun paymentValues(payment: DebtPayment): ContentValues = ContentValues().apply {
        if (payment.id > 0L) put("id", payment.id)
        put("debt_id", payment.debtId)
        put("amount_cents", payment.amountCents)
        put("date_epoch_day", payment.dateEpochDay)
        put("note", payment.note.trim())
    }

    private fun recurringValues(entry: RecurringEntry): ContentValues = ContentValues().apply {
        if (entry.id > 0L) put("id", entry.id)
        put("type", entry.type)
        put("category_id", entry.categoryId)
        put("amount_cents", entry.amountCents)
        put("description", entry.description.trim())
        put("frequency", entry.frequency)
        put("start_epoch_day", entry.startEpochDay)
        put("next_epoch_day", entry.nextEpochDay)
        put("status", entry.status)
        put("active", if (entry.active) 1 else 0)
        put("created_at", entry.createdAt)
    }

    private fun count(db: SQLiteDatabase, table: String): Long {
        db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    private fun countEntriesForCategory(db: SQLiteDatabase, categoryId: Long, type: String): Long {
        db.rawQuery(
            "SELECT COUNT(*) FROM entries WHERE category_id = ? AND type = ?",
            arrayOf(categoryId.toString(), type),
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    private fun countRecurringForCategory(db: SQLiteDatabase, categoryId: Long, type: String): Long {
        db.rawQuery(
            "SELECT COUNT(*) FROM recurring WHERE category_id = ? AND type = ?",
            arrayOf(categoryId.toString(), type),
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    private fun categoryExists(db: SQLiteDatabase, type: String, categoryId: Long): Boolean {
        val table = if (type == TYPE_INCOME) "income_categories" else "categories"
        db.rawQuery("SELECT 1 FROM $table WHERE id = ? LIMIT 1", arrayOf(categoryId.toString())).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    private fun debtStatus(remaining: Long, original: Long): String = when {
        remaining <= 0L -> "paid"
        remaining >= original -> "pending"
        else -> "partially_paid"
    }

    private fun categoriesToJson(categories: List<Category>): JSONArray = JSONArray().apply {
        categories.forEach { category ->
            put(JSONObject().apply {
                put("id", category.id)
                put("name", category.name)
                put("colorIndex", category.colorIndex)
            })
        }
    }

    private fun entriesToJson(entries: List<Entry>): JSONArray = JSONArray().apply {
        entries.forEach { entry ->
            put(JSONObject().apply {
                put("id", entry.id)
                put("type", entry.type)
                put("categoryId", entry.categoryId)
                put("amountCents", entry.amountCents)
                put("description", entry.description)
                put("dateEpochDay", entry.dateEpochDay)
                put("status", entry.status)
                put("receiptPath", entry.receiptPath ?: JSONObject.NULL)
                put("createdAt", entry.createdAt)
            })
        }
    }

    private fun budgetsToJson(budgets: List<Budget>): JSONArray = JSONArray().apply {
        budgets.forEach { budget ->
            put(JSONObject().apply {
                put("id", budget.id)
                put("categoryId", budget.categoryId)
                put("monthKey", budget.monthKey)
                put("amountCents", budget.amountCents)
            })
        }
    }

    private fun debtsToJson(debts: List<Debt>): JSONArray = JSONArray().apply {
        debts.forEach { debt ->
            put(JSONObject().apply {
                put("id", debt.id)
                put("creditor", debt.creditor)
                put("amountCents", debt.amountCents)
                put("remainingCents", debt.remainingCents)
                put("dueEpochDay", debt.dueEpochDay ?: JSONObject.NULL)
                put("description", debt.description)
                put("status", debt.status)
                put("createdAt", debt.createdAt)
            })
        }
    }

    private fun paymentsToJson(payments: List<DebtPayment>): JSONArray = JSONArray().apply {
        payments.forEach { payment ->
            put(JSONObject().apply {
                put("id", payment.id)
                put("debtId", payment.debtId)
                put("amountCents", payment.amountCents)
                put("dateEpochDay", payment.dateEpochDay)
                put("note", payment.note)
            })
        }
    }

    private fun recurringToJson(recurring: List<RecurringEntry>): JSONArray = JSONArray().apply {
        recurring.forEach { entry ->
            put(JSONObject().apply {
                put("id", entry.id)
                put("type", entry.type)
                put("categoryId", entry.categoryId)
                put("amountCents", entry.amountCents)
                put("description", entry.description)
                put("frequency", entry.frequency)
                put("startEpochDay", entry.startEpochDay)
                put("nextEpochDay", entry.nextEpochDay)
                put("status", entry.status)
                put("active", entry.active)
                put("createdAt", entry.createdAt)
            })
        }
    }

    private fun AppSettings.toJson(): JSONObject = JSONObject().apply {
        put("currencyCode", currencyCode)
        put("currencySymbol", currencySymbol)
        put("decimalPlaces", decimalPlaces)
        put("monthlyGoalCents", monthlyGoalCents)
        put("themeMode", themeMode)
        put("privacyMode", privacyMode)
        put("displayName", displayName)
    }

    private fun JSONObject.toSettings(): AppSettings = AppSettings(
        currencyCode = optString("currencyCode", "TZS"),
        currencySymbol = optString("currencySymbol", "TSh"),
        decimalPlaces = optInt("decimalPlaces", 0).coerceIn(0, 2),
        monthlyGoalCents = optLong("monthlyGoalCents", 0L).coerceAtLeast(0L),
        themeMode = optString("themeMode", "system"),
        privacyMode = optBoolean("privacyMode", false),
        displayName = optString("displayName", ""),
    )

    private fun JSONArray.toCategories(): List<Category> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            add(
                Category(
                    id = item.optLong("id", 0L),
                    name = item.optString("name", "Category"),
                    colorIndex = item.optInt("colorIndex", 0),
                ),
            )
        }
    }

    private fun JSONArray.toEntries(): List<Entry> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            val type = item.optString("type", TYPE_EXPENSE)
            add(
                Entry(
                    id = item.optLong("id", 0L),
                    type = type,
                    categoryId = item.optLong("categoryId", 0L),
                    amountCents = item.optLong("amountCents", 0L),
                    description = item.optString("description", ""),
                    dateEpochDay = item.optLong("dateEpochDay", LocalDate.now().toEpochDay()),
                    status = item.optString("status", defaultStatus(type)),
                    receiptPath = if (item.isNull("receiptPath")) null else item.optString("receiptPath", ""),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                ),
            )
        }
    }

    private fun JSONArray.toBudgets(): List<Budget> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            add(
                Budget(
                    id = item.optLong("id", 0L),
                    categoryId = item.optLong("categoryId", 0L),
                    monthKey = item.optString("monthKey", monthKey(YearMonth.now())),
                    amountCents = item.optLong("amountCents", 0L),
                ),
            )
        }
    }

    private fun JSONArray.toDebts(): List<Debt> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            add(
                Debt(
                    id = item.optLong("id", 0L),
                    creditor = item.optString("creditor", "Debt"),
                    amountCents = item.optLong("amountCents", 0L),
                    remainingCents = item.optLong("remainingCents", 0L),
                    dueEpochDay = if (item.isNull("dueEpochDay")) null else item.optLong("dueEpochDay", 0L),
                    description = item.optString("description", ""),
                    status = item.optString("status", "pending"),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                ),
            )
        }
    }

    private fun JSONArray.toPayments(): List<DebtPayment> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            add(
                DebtPayment(
                    id = item.optLong("id", 0L),
                    debtId = item.optLong("debtId", 0L),
                    amountCents = item.optLong("amountCents", 0L),
                    dateEpochDay = item.optLong("dateEpochDay", LocalDate.now().toEpochDay()),
                    note = item.optString("note", ""),
                ),
            )
        }
    }

    private fun JSONArray.toRecurring(): List<RecurringEntry> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            val type = item.optString("type", TYPE_EXPENSE)
            add(
                RecurringEntry(
                    id = item.optLong("id", 0L),
                    type = type,
                    categoryId = item.optLong("categoryId", 0L),
                    amountCents = item.optLong("amountCents", 0L),
                    description = item.optString("description", ""),
                    frequency = item.optString("frequency", FREQ_MONTHLY),
                    startEpochDay = item.optLong("startEpochDay", LocalDate.now().toEpochDay()),
                    nextEpochDay = item.optLong("nextEpochDay", LocalDate.now().toEpochDay()),
                    status = item.optString("status", defaultStatus(type)),
                    active = item.optBoolean("active", true),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                ),
            )
        }
    }

    companion object {
        private const val TAG = "FinanceRepository"
        private const val CATEGORY_COLOR_COUNT = 11L
    }
}
