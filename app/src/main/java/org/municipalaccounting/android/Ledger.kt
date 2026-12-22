package org.municipalaccounting.android

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal

object Accounting {
    fun paise(text: String): Long = BigDecimal(text).movePointRight(2).longValueExact().also { require(it > 0) { "Amount must be positive" } }
    fun classification(code: String): Int {
        require(code.matches(Regex("\\d{7}"))) { "Select a three-digit function and four-digit object code" }
        return code[3].digitToInt().also { require(it in 1..4) { "Object code must start with 1, 2, 3 or 4" } }
    }
    fun amount(paise: Long): String = BigDecimal.valueOf(paise, 2).toPlainString()
}

class Ledger(context: Context) : SQLiteOpenHelper(context, "municipalaccounting.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE heads(code TEXT PRIMARY KEY, name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE vouchers(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, narration TEXT NOT NULL, debit TEXT NOT NULL REFERENCES heads(code), credit TEXT NOT NULL REFERENCES heads(code), amount INTEGER NOT NULL CHECK(amount>0))")
        db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, date TEXT NOT NULL, title TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', amount INTEGER NOT NULL DEFAULT 0, scheme TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'Draft')")
    }
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { error("Migration required") }
    fun addHead(function: String, obj: String, name: String) {
        val code = function + obj
        Accounting.classification(code)
        require(name.isNotBlank()) { "Enter account name" }
        writableDatabase.execSQL("INSERT INTO heads VALUES(?,?)", arrayOf(code, name.trim()))
    }
    fun post(date: String, narration: String, debit: String, credit: String, amount: String) {
        java.time.LocalDate.parse(date)
        require(narration.isNotBlank()) { "Enter narration" }
        require(debit != credit) { "Debit and credit heads must differ" }
        Accounting.classification(debit); Accounting.classification(credit)
        writableDatabase.execSQL("INSERT INTO vouchers(date,narration,debit,credit,amount) VALUES(?,?,?,?,?)", arrayOf(date,narration,debit,credit,Accounting.paise(amount)))
    }
    fun heads(): List<Pair<String,String>> = readableDatabase.rawQuery("SELECT code,name FROM heads ORDER BY code", null).use { c -> buildList { while(c.moveToNext()) add(c.getString(0) to c.getString(1)) } }
    fun journal(): List<String> = readableDatabase.rawQuery("SELECT id,date,narration,debit,credit,amount FROM vouchers ORDER BY id DESC", null).use { c -> buildList { while(c.moveToNext()) add("JV-${c.getLong(0)} · ${c.getString(1)}\n${c.getString(2)}\nDr ${c.getString(3)} / Cr ${c.getString(4)}\n₹${Accounting.amount(c.getLong(5))}") } }
    fun balances(): List<String> = readableDatabase.rawQuery("SELECT h.code,h.name,COALESCE(SUM(CASE WHEN v.debit=h.code THEN v.amount ELSE -v.amount END),0) FROM heads h LEFT JOIN vouchers v ON h.code=v.debit OR h.code=v.credit GROUP BY h.code,h.name ORDER BY h.code", null).use { c -> buildList { while(c.moveToNext()) { val n=c.getLong(2); add("${c.getString(0)} · ${c.getString(1)}\n₹${Accounting.amount(kotlin.math.abs(n))} ${if(n>=0) "Dr" else "Cr"}") } } }
    fun addEntry(kind:String,date:String,title:String,detail:String,amount:String,scheme:String,status:String="Posted") {
        java.time.LocalDate.parse(date); require(title.isNotBlank()) { "Enter a title" }
        val value=if(amount.isBlank()) 0L else Accounting.paise(amount)
        writableDatabase.execSQL("INSERT INTO entries(kind,date,title,detail,amount,scheme,status) VALUES(?,?,?,?,?,?,?)", arrayOf(kind,date,title.trim(),detail.trim(),value,scheme.trim(),status))
    }
    fun entries(kind:String): List<String> = readableDatabase.rawQuery("SELECT date,title,detail,amount,scheme,status FROM entries WHERE kind=? ORDER BY id DESC", arrayOf(kind)).use { c -> buildList { while(c.moveToNext()) add("${c.getString(0)} · ${c.getString(1)}\n${c.getString(2)}\n${if(c.getLong(3)>0) "₹${Accounting.amount(c.getLong(3))}" else ""}${if(c.getString(4).isNotBlank()) " · ${c.getString(4)}" else ""} · ${c.getString(5)}") } }
    fun exportJson(): String = readableDatabase.rawQuery("SELECT kind,date,title,detail,amount,scheme,status FROM entries ORDER BY id",null).use { c -> buildString { append("[\n"); var first=true; while(c.moveToNext()) { if(!first) append(",\n"); first=false; append("{\"kind\":\"${c.getString(0)}\",\"date\":\"${c.getString(1)}\",\"title\":\"${c.getString(2).replace("\"","\\\"")}\",\"detail\":\"${c.getString(3).replace("\"","\\\"")}\",\"amount\":${c.getLong(4)},\"scheme\":\"${c.getString(5)}\",\"status\":\"${c.getString(6)}\"}") }; append("\n]") } }
}
