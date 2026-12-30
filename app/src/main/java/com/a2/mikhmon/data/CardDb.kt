package com.a2.mikhmon.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local record of cards and batches. The router stays the source of truth for
 * limits; this database remembers what was sold, to whom, and when.
 */
/** Where a card sits in its life: printed, handed to a seller, used, or finished. */
enum class CardStatus(val label: String) {
    NEW("جديد"), SOLD("متباع"), USED("مستخدم"), EXPIRED("منتهي")
}

/** One row of the card register, as the shop sees it. */
data class CardRow(
    val code: String,
    val pkgId: String,
    val price: Int,
    val createdAt: String,
    val soldAt: String?,
    val soldBy: String?,
    val firstUsedAt: String?,
    val expiresAtMs: Long?
) {
    fun status(now: Long = System.currentTimeMillis()): CardStatus = when {
        expiresAtMs != null && expiresAtMs > 0 && expiresAtMs < now -> CardStatus.EXPIRED
        !firstUsedAt.isNullOrBlank() -> CardStatus.USED
        !soldAt.isNullOrBlank() -> CardStatus.SOLD
        else -> CardStatus.NEW
    }
}

/** One line of the audit trail: who did what, to which card, and when. */
data class AuditEntry(
    val at: String,
    val actor: String,
    val action: String,
    val target: String,
    val detail: String
) {
    val actionLabel: String
        get() = when (action) {
            "issue" -> "إصدار"
            "sell" -> "بيع"
            "use" -> "استخدام"
            "reset" -> "إرجاع"
            "print" -> "طباعة"
            "package" -> "تعديل باقة"
            "design" -> "تعديل تصميم"
            else -> action
        }
}

class CardDb(ctx: Context) : android.database.sqlite.SQLiteOpenHelper(ctx, "cards.db", null, 4) {

    override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE cards (
                code TEXT PRIMARY KEY,
                limit_bytes INTEGER,
                price INTEGER,
                opened_at TEXT,
                created_at TEXT,
                batch_id INTEGER,
                customer_name TEXT,
                customer_phone TEXT,
                pkg_id TEXT,
                owner TEXT,
                sold_at TEXT,
                sold_by TEXT,
                first_used_at TEXT,
                expires_at INTEGER)"""
        )
        db.execSQL(
            "CREATE TABLE batches (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at TEXT, package_id TEXT, qty INTEGER, price INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE audit (id INTEGER PRIMARY KEY AUTOINCREMENT, at TEXT, actor TEXT, action TEXT, target TEXT, detail TEXT)"
        )
    }

    override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE cards ADD COLUMN created_at TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN batch_id INTEGER")
            db.execSQL("ALTER TABLE cards ADD COLUMN customer_name TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN customer_phone TEXT")
            db.execSQL("CREATE TABLE IF NOT EXISTS batches (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at TEXT, package_id TEXT, qty INTEGER, price INTEGER)")
        }
        if (oldVersion < 4) {
            db.execSQL("CREATE TABLE IF NOT EXISTS audit (id INTEGER PRIMARY KEY AUTOINCREMENT, at TEXT, actor TEXT, action TEXT, target TEXT, detail TEXT)")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE cards ADD COLUMN pkg_id TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN owner TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN sold_at TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN sold_by TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN first_used_at TEXT")
            db.execSQL("ALTER TABLE cards ADD COLUMN expires_at INTEGER")
        }
    }

    fun openedAt(code: String): String? {
        readableDatabase.query("cards", arrayOf("opened_at"), "code=?", arrayOf(code), null, null, null).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun markOpened(code: String, limitBytes: Long, price: Int, day: String) {
        writableDatabase.execSQL(
            "INSERT OR IGNORE INTO cards(code, limit_bytes, price, opened_at) VALUES(?,?,?,?)",
            arrayOf(code, limitBytes, price, day)
        )
    }

    fun saveBatch(codes: List<String>, pkg: Pkg, owner: String = ""): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = android.content.ContentValues()
            cv.put("created_at", today())
            cv.put("package_id", pkg.id)
            cv.put("qty", codes.size)
            cv.put("price", pkg.price)
            val batchId = db.insert("batches", null, cv)
            for (code in codes) {
                val c = android.content.ContentValues()
                c.put("code", code)
                c.put("limit_bytes", pkg.bytes)
                c.put("price", pkg.price)
                c.put("created_at", today())
                c.put("batch_id", batchId)
                c.put("pkg_id", pkg.id)
                if (owner.isNotBlank()) c.put("owner", owner)
                db.insertWithOnConflict("cards", null, c, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
            log("", "issue", "${codes.size} كارت", pkg.label)
            return batchId
        } finally {
            db.endTransaction()
        }
    }

    fun log(actor: String, action: String, target: String, detail: String = "") {
        writableDatabase.execSQL(
            "INSERT INTO audit(at, actor, action, target, detail) VALUES(?,?,?,?,?)",
            arrayOf(nowStamp(), actor.ifBlank { "المالك" }, action, target, detail)
        )
    }

    fun audit(limit: Int = 200): List<AuditEntry> {
        val out = ArrayList<AuditEntry>()
        readableDatabase.rawQuery(
            "SELECT at, actor, action, target, detail FROM audit ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(AuditEntry(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4) ?: ""))
            }
        }
        return out
    }

    /** The whole register, newest first. */
    fun cards(limit: Int = 400): List<CardRow> {
        val out = ArrayList<CardRow>()
        readableDatabase.rawQuery(
            "SELECT code, COALESCE(pkg_id,''), COALESCE(price,0), COALESCE(created_at,''), sold_at, sold_by, first_used_at, expires_at " +
                "FROM cards ORDER BY rowid DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    CardRow(
                        code = c.getString(0),
                        pkgId = c.getString(1),
                        price = c.getInt(2),
                        createdAt = c.getString(3),
                        soldAt = c.getString(4),
                        soldBy = c.getString(5),
                        firstUsedAt = c.getString(6),
                        expiresAtMs = if (c.isNull(7)) null else c.getLong(7)
                    )
                )
            }
        }
        return out
    }

    fun markSold(code: String, by: String, price: Int) {
        writableDatabase.execSQL(
            "INSERT OR IGNORE INTO cards(code, price, created_at) VALUES(?,?,?)",
            arrayOf(code, price, today())
        )
        writableDatabase.execSQL(
            "UPDATE cards SET sold_at=?, sold_by=? WHERE code=?",
            arrayOf(nowStamp(), by.ifBlank { "الكافيه" }, code)
        )
        log(by.ifBlank { "الكافيه" }, "sell", code, "$price ج.م")
    }

    fun markUsed(code: String, pkg: Pkg) {
        val expires = System.currentTimeMillis() + uptimeMs(pkg.uptime)
        writableDatabase.execSQL(
            "INSERT OR IGNORE INTO cards(code, price, created_at) VALUES(?,?,?)",
            arrayOf(code, pkg.price, today())
        )
        writableDatabase.execSQL(
            "UPDATE cards SET first_used_at=?, expires_at=?, pkg_id=? WHERE code=?",
            arrayOf(nowStamp(), expires.toString(), pkg.id, code)
        )
        log("", "use", code, pkg.label)
    }

    fun resetStatus(code: String) {
        writableDatabase.execSQL(
            "UPDATE cards SET sold_at=NULL, sold_by=NULL, first_used_at=NULL, expires_at=NULL WHERE code=?",
            arrayOf(code)
        )
        log("", "reset", code)
    }

    fun customer(code: String): Pair<String, String>? {
        readableDatabase.query("cards", arrayOf("customer_name", "customer_phone"), "code=?", arrayOf(code), null, null, null).use { c ->
            if (!c.moveToFirst()) return null
            return (c.getString(0) ?: "") to (c.getString(1) ?: "")
        }
    }

    fun saveCustomer(code: String, name: String, phone: String) {
        writableDatabase.execSQL(
            "INSERT OR IGNORE INTO cards(code, limit_bytes, price, created_at) VALUES(?,0,0,?)",
            arrayOf(code, today())
        )
        writableDatabase.execSQL("UPDATE cards SET customer_name=?, customer_phone=? WHERE code=?", arrayOf(name, phone, code))
    }

    /**
     * Money belongs to the day the card was sold, not the day the customer first
     * used it. Rows from before this rule have no sold date, so they fall back to
     * the day the card opened.
     */
    fun sales(since: String): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        readableDatabase.rawQuery(
            "SELECT sold_at, opened_at, price FROM cards WHERE sold_at IS NOT NULL OR opened_at IS NOT NULL",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val day = dayOf(c.getString(0)) ?: dayOf(c.getString(1)) ?: continue
                if (day >= since) out.add(day to c.getInt(2))
            }
        }
        return out.sortedBy { it.first }
    }

    fun revenueOn(day: String): Int = sales(day).filter { it.first == day }.sumOf { it.second }

    fun revenueByPackage(day: String): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        readableDatabase.rawQuery(
            "SELECT price, COUNT(*) FROM cards WHERE " + dayMatch(day) + " GROUP BY price ORDER BY price DESC",
            null
        ).use { c ->
            while (c.moveToNext()) out.add(c.getInt(0) to c.getInt(1))
        }
        return out
    }

    fun countOn(day: String): Int = sales(day).count { it.first == day }

    private fun dayMatch(day: String): String =
        "(substr(sold_at,1,10)='$day' OR (sold_at IS NULL AND opened_at='$day'))"

    /** yyyy-MM-dd out of a stamp; old rows are dd/MM with no year, so use this year. */
    private fun dayOf(stamp: String?): String? {
        if (stamp.isNullOrBlank()) return null
        val s = stamp.trim()
        if (s.length >= 10 && s[4] == '-' && s[7] == '-') return s.substring(0, 10)
        if (s.length >= 5 && s[2] == '/') {
            val d = s.substring(0, 2)
            val m = s.substring(3, 5)
            val year = SimpleDateFormat("yyyy", Locale.US).format(Date())
            return "$year-$m-$d"
        }
        return null
    }

    companion object {
        fun nowStamp(): String =
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        fun uptimeMs(uptime: String): Long = when (uptime) {
            "1h" -> 3_600_000L
            "2h" -> 7_200_000L
            "3h" -> 10_800_000L
            "6h" -> 21_600_000L
            "12h" -> 43_200_000L
            "1d" -> 86_400_000L
            "7d" -> 604_800_000L
            "30d" -> 2_592_000_000L
            else -> 3_600_000L
        }

        fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        fun yesterday(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - 86_400_000L))

        fun priceFor(limitBytes: Long): Int = Packages.byBytes(limitBytes)?.price ?: 0
    }
}
