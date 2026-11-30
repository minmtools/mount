package com.minmtools.mount.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.minmtools.mount.model.Account
import com.minmtools.mount.model.Movement
import com.minmtools.mount.model.Summary
import java.time.YearMonth
import java.time.ZoneId

class LedgerStore(context: Context) : SQLiteOpenHelper(context, "mount.db", null, 1) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE accounts (id INTEGER PRIMARY KEY, name TEXT NOT NULL, currency TEXT NOT NULL, opening INTEGER NOT NULL)")
        db.execSQL("""CREATE TABLE movements (
            id INTEGER PRIMARY KEY, account_id INTEGER NOT NULL REFERENCES accounts(id),
            amount INTEGER NOT NULL CHECK(amount != 0), recorded_at INTEGER NOT NULL, note TEXT NOT NULL
        )""")
        db.execSQL("CREATE INDEX movements_by_account_date ON movements(account_id, recorded_at DESC, id DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing migration from $oldVersion to $newVersion")
    }

    fun account(): Account? = readableDatabase.rawQuery(
        "SELECT name, currency, opening FROM accounts WHERE id = 1", null
    ).use { if (it.moveToFirst()) Account(it.getString(0), it.getString(1), it.getLong(2)) else null }

    fun create(account: Account) {
        val values = ContentValues().apply {
            put("id", 1)
            put("name", account.name)
            put("currency", account.currency)
            put("opening", account.opening)
        }
        writableDatabase.insertOrThrow("accounts", null, values)
    }

    fun record(movement: Movement) {
        val values = ContentValues().apply {
            put("account_id", 1)
            put("amount", movement.amount)
            put("recorded_at", movement.recordedAt)
            put("note", movement.note)
        }
        writableDatabase.insertOrThrow("movements", null, values)
    }

    fun summary(account: Account, month: YearMonth, zone: ZoneId): Summary {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val summary = Summary(account.opening)
        readableDatabase.rawQuery("SELECT amount, recorded_at FROM movements WHERE account_id = 1", null).use {
            while (it.moveToNext()) summary.include(it.getLong(0), it.getLong(1) in start until end)
        }
        return summary
    }

    fun recent(): List<Movement> = movements(limit = 3)

    fun movements(limit: Int? = null): List<Movement> {
        val result = mutableListOf<Movement>()
        readableDatabase.query(
            "movements", arrayOf("amount", "recorded_at", "note"), "account_id = 1", null,
            null, null, "recorded_at DESC, id DESC", limit?.toString()
        ).use {
            while (it.moveToNext()) result.add(Movement(it.getLong(0), it.getLong(1), it.getString(2)))
        }
        return result
    }
}
