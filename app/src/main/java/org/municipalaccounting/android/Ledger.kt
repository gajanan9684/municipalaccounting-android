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
    fun classification13(code: String): Int {
        require(code.matches(Regex("\\d{13}"))) { "Budget code must contain exactly 13 digits" }
        return code[3].digitToInt().also { require(it in 1..4) { "The fourth digit must be 1, 2, 3 or 4" } }
    }
    fun amount(paise: Long): String = BigDecimal.valueOf(paise, 2).toPlainString()
}

class Ledger(private val appContext: Context) : SQLiteOpenHelper(appContext, "municipalaccounting.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE heads(code TEXT PRIMARY KEY, name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE vouchers(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, narration TEXT NOT NULL, debit TEXT NOT NULL REFERENCES heads(code), credit TEXT NOT NULL REFERENCES heads(code), amount INTEGER NOT NULL CHECK(amount>0))")
        db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, date TEXT NOT NULL, title TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', amount INTEGER NOT NULL DEFAULT 0, scheme TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'Draft')")
        createOperationalTables(db)
    }
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { if (oldVersion < 2) createOperationalTables(db); if (oldVersion < 3) try { db.execSQL("ALTER TABLE budgets ADD COLUMN budgetCode TEXT NOT NULL DEFAULT ''") } catch (_: Exception) { } }
    private fun createOperationalTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS budgets(id INTEGER PRIMARY KEY AUTOINCREMENT, budgetCode TEXT NOT NULL, functionCode TEXT NOT NULL, objectCode TEXT NOT NULL, category TEXT NOT NULL, financialYear TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount>=0), authority TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE IF NOT EXISTS grants(id INTEGER PRIMARY KEY AUTOINCREMENT, scheme TEXT NOT NULL, nature TEXT NOT NULL, authority TEXT NOT NULL, period TEXT NOT NULL, sanctioned INTEGER NOT NULL CHECK(sanctioned>=0), received INTEGER NOT NULL DEFAULT 0 CHECK(received>=0 AND received<=sanctioned))")
        db.execSQL("CREATE TABLE IF NOT EXISTS banks(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, accountNumber TEXT NOT NULL, ifsc TEXT NOT NULL, ledgerCode TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS cheques(id INTEGER PRIMARY KEY AUTOINCREMENT, bankId INTEGER NOT NULL, seriesFrom TEXT NOT NULL, seriesTo TEXT NOT NULL, nextNumber INTEGER NOT NULL, FOREIGN KEY(bankId) REFERENCES banks(id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS payments(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, scheme TEXT NOT NULL, voucher TEXT NOT NULL, accountCode TEXT NOT NULL, amount INTEGER NOT NULL, bankId INTEGER, chequeNumber TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'Draft')")
        db.execSQL("CREATE TABLE IF NOT EXISTS audit(id INTEGER PRIMARY KEY AUTOINCREMENT, at TEXT NOT NULL, action TEXT NOT NULL, detail TEXT NOT NULL)")
    }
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
    fun addBudget(code:String, category:String, year:String, amount:String, authority:String="") {
        Accounting.classification13(code)
        val function=code.substring(0,3); val objectCode=code.substring(3,7)
        val value=if(amount.isBlank()) 0L else Accounting.paise(amount)
        writableDatabase.execSQL("INSERT INTO budgets(budgetCode,functionCode,objectCode,category,financialYear,amount,authority) VALUES(?,?,?,?,?,?,?)",arrayOf(code,function,objectCode,category,year,value,authority.trim()))
        audit("Budget added","$code · $category · $year")
    }
    fun budgets(): List<String> = readableDatabase.rawQuery("SELECT budgetCode,category,financialYear,amount,authority FROM budgets ORDER BY id DESC",null).use { c -> buildList { while(c.moveToNext()) add("${c.getString(0)} · ${c.getString(1)} · ${c.getString(2)}\n₹${Accounting.amount(c.getLong(3))}${if(c.getString(4).isNotBlank()) " · ${c.getString(4)}" else ""}") } }
    fun budgetHeads(): List<Pair<String,String>> = appContext.assets.open("budget_heads.tsv").bufferedReader().useLines { lines -> lines.mapNotNull { line -> val p=line.split('\t',limit=2); if(p.size==2) p[0] to p[1] else null }.toList() }
    fun addGrant(scheme:String,nature:String,authority:String,period:String,sanctioned:String,received:String) {
        require(scheme.isNotBlank() && nature.isNotBlank() && authority.isNotBlank()) { "Scheme, nature and sanctioning authority are required" }
        val s=Accounting.paise(sanctioned); val r=if(received.isBlank()) 0L else Accounting.paise(received); require(r<=s) { "Grant received cannot exceed sanctioned amount" }
        writableDatabase.execSQL("INSERT INTO grants(scheme,nature,authority,period,sanctioned,received) VALUES(?,?,?,?,?,?)",arrayOf(scheme.trim(),nature.trim(),authority.trim(),period.trim(),s,r)); audit("Grant added",scheme)
    }
    fun grants(): List<String> = readableDatabase.rawQuery("SELECT scheme,nature,authority,period,sanctioned,received FROM grants ORDER BY id DESC",null).use { c -> buildList { while(c.moveToNext()) { val s=c.getLong(4); val r=c.getLong(5); add("${c.getString(0)} · ${c.getString(1)}\nSanctioned ₹${Accounting.amount(s)} · Received ₹${Accounting.amount(r)} · Balance ₹${Accounting.amount(s-r)}\n${c.getString(2)} · ${c.getString(3)}") } } }
    fun addBank(name:String,account:String,ifsc:String,ledgerCode:String) { require(name.isNotBlank()&&account.isNotBlank()&&ifsc.isNotBlank()&&ledgerCode.isNotBlank()) { "All bank fields are required" }; writableDatabase.execSQL("INSERT INTO banks(name,accountNumber,ifsc,ledgerCode) VALUES(?,?,?,?)",arrayOf(name.trim(),account.trim(),ifsc.trim(),ledgerCode.trim())); audit("Bank added",name) }
    fun banks(): List<String> = readableDatabase.rawQuery("SELECT name,accountNumber,ifsc,ledgerCode FROM banks ORDER BY id DESC",null).use { c -> buildList { while(c.moveToNext()) add("${c.getString(0)} · ${c.getString(1)} · ${c.getString(2)}\nLedger head: ${c.getString(3)}") } }
    fun addPayment(date:String,scheme:String,voucher:String,account:String,amount:String,cheque:String="") { java.time.LocalDate.parse(date); require(scheme.isNotBlank()&&voucher.isNotBlank()&&account.isNotBlank()) { "Scheme, voucher and account are required" }; val value=Accounting.paise(amount); writableDatabase.execSQL("INSERT INTO payments(date,scheme,voucher,accountCode,amount,chequeNumber,status) VALUES(?,?,?,?,?,?,?)",arrayOf(date,scheme.trim(),voucher.trim(),account.trim(),value,cheque.trim(),"Posted")); audit("Form 64 payment", "$voucher · $scheme") }
    fun payments(): List<String> = readableDatabase.rawQuery("SELECT date,scheme,voucher,accountCode,amount,chequeNumber,status FROM payments ORDER BY id DESC",null).use { c -> buildList { while(c.moveToNext()) add("${c.getString(0)} · ${c.getString(2)} · ${c.getString(1)}\n${c.getString(3)} · ₹${Accounting.amount(c.getLong(4))}${if(c.getString(5).isNotBlank()) " · Cheque ${c.getString(5)}" else ""} · ${c.getString(6)}") } }
    fun audit(action:String,detail:String) { writableDatabase.execSQL("INSERT INTO audit(at,action,detail) VALUES(?,?,?)",arrayOf(java.time.Instant.now().toString(),action,detail)) }
    fun auditTrail(): List<String> = readableDatabase.rawQuery("SELECT at,action,detail FROM audit ORDER BY id DESC",null).use { c -> buildList { while(c.moveToNext()) add("${c.getString(0)} · ${c.getString(1)}\n${c.getString(2)}") } }
    fun entries(kind:String): List<String> = readableDatabase.rawQuery("SELECT date,title,detail,amount,scheme,status FROM entries WHERE kind=? ORDER BY id DESC", arrayOf(kind)).use { c -> buildList { while(c.moveToNext()) add("${c.getString(0)} · ${c.getString(1)}\n${c.getString(2)}\n${if(c.getLong(3)>0) "₹${Accounting.amount(c.getLong(3))}" else ""}${if(c.getString(4).isNotBlank()) " · ${c.getString(4)}" else ""} · ${c.getString(5)}") } }
    fun exportJson(): String = readableDatabase.rawQuery("SELECT kind,date,title,detail,amount,scheme,status FROM entries ORDER BY id",null).use { c -> buildString { append("[\n"); var first=true; while(c.moveToNext()) { if(!first) append(",\n"); first=false; append("{\"kind\":\"${c.getString(0)}\",\"date\":\"${c.getString(1)}\",\"title\":\"${c.getString(2).replace("\"","\\\"")}\",\"detail\":\"${c.getString(3).replace("\"","\\\"")}\",\"amount\":${c.getLong(4)},\"scheme\":\"${c.getString(5)}\",\"status\":\"${c.getString(6)}\"}") }; append("\n]") } }
}
