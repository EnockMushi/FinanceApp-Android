package com.financeapp.android.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class FinanceDb(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createSchema(db)
        insertDefaultCategories(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the initial on-device schema. Future migrations go here.
    }

    private fun createSchema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                color_index INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS income_categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                color_index INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL,
                category_id INTEGER NOT NULL,
                amount_cents INTEGER NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                date_epoch_day INTEGER NOT NULL,
                status TEXT NOT NULL,
                receipt_path TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_date ON entries(date_epoch_day)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_type ON entries(type)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_category ON entries(category_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS budgets (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category_id INTEGER NOT NULL,
                month_key TEXT NOT NULL,
                amount_cents INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_budget_unique ON budgets(category_id, month_key)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS debts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                creditor TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                remaining_cents INTEGER NOT NULL,
                due_epoch_day INTEGER,
                description TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'pending',
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS debt_payments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                debt_id INTEGER NOT NULL,
                amount_cents INTEGER NOT NULL,
                date_epoch_day INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_debt_payments_debt ON debt_payments(debt_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recurring (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL,
                category_id INTEGER NOT NULL,
                amount_cents INTEGER NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                frequency TEXT NOT NULL DEFAULT 'monthly',
                start_epoch_day INTEGER NOT NULL,
                next_epoch_day INTEGER NOT NULL,
                status TEXT NOT NULL,
                active INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_recurring_next ON recurring(active, next_epoch_day)")
    }

    companion object {
        const val DATABASE_NAME = "financeapp.db"
        const val VERSION = 1

        fun insertDefaultCategories(db: SQLiteDatabase) {
            for (category in DEFAULT_EXPENSE_CATEGORIES) {
                val values = ContentValues().apply {
                    put("name", category.name)
                    put("color_index", category.colorIndex)
                }
                db.insertWithOnConflict("categories", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            for (category in DEFAULT_INCOME_CATEGORIES) {
                val values = ContentValues().apply {
                    put("name", category.name)
                    put("color_index", category.colorIndex)
                }
                db.insertWithOnConflict("income_categories", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
    }
}
